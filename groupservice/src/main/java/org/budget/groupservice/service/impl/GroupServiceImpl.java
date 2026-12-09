package org.budget.groupservice.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.budget.groupservice.client.UserDirectory;
import org.budget.groupservice.dto.request.CreateGroupRequest;
import org.budget.groupservice.dto.request.GoalRequests.CreateGoalRequest;
import org.budget.groupservice.dto.request.GoalRequests.UpdateGoalRequest;
import org.budget.groupservice.dto.request.UpdateGroupRequest;
import org.budget.groupservice.dto.request.UpdateMemberRequest;
import org.budget.groupservice.dto.response.GroupResponses.GoalResponse;
import org.budget.groupservice.dto.response.GroupResponses.GroupResponse;
import org.budget.groupservice.dto.response.GroupResponses.InternalGroupResponse;
import org.budget.groupservice.dto.response.GroupResponses.InviteCodeResponse;
import org.budget.groupservice.dto.response.GroupResponses.MembershipResponse;
import org.budget.groupservice.dto.response.GroupResponses.UserMembership;
import org.budget.groupservice.exception.ApiException;
import org.budget.groupservice.model.FamilyGroup;
import org.budget.groupservice.model.GroupGoal;
import org.budget.groupservice.model.GroupMember;
import org.budget.groupservice.model.GroupRole;
import org.budget.groupservice.model.GroupType;
import org.budget.groupservice.model.MemberStatus;
import org.budget.groupservice.repository.FamilyGroupRepository;
import org.budget.groupservice.repository.GroupGoalRepository;
import org.budget.groupservice.repository.GroupMemberRepository;
import org.budget.groupservice.service.GroupResponseMapper;
import org.budget.groupservice.service.GroupService;
import org.budget.groupservice.service.InviteCodeGenerator;
import org.budget.commonaudit.events.BudgetEvents;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class GroupServiceImpl implements GroupService {
    /** Пользователь может состоять максимум в 5 общих группах (личный счёт и архив не считаются). */
    static final int MAX_GROUPS_PER_USER = 5;
    static final String PERSONAL_NAME = "Личный счёт";
    static final String PERSONAL_ICON = "👤";
    static final String DEFAULT_CURRENCY = "BYN";
    private static final int MAX_CATEGORY_ID_LENGTH = 32;

    private final FamilyGroupRepository groupRepository;
    private final GroupMemberRepository memberRepository;
    private final GroupGoalRepository goalRepository;
    private final UserDirectory userDirectory;
    private final InviteCodeGenerator inviteCodeGenerator;
    private final GroupResponseMapper mapper;
    private final ApplicationEventPublisher events;

    // ------------------------------------------------------------------ группы

    @Override
    public List<GroupResponse> myGroups(UUID userId) {
        // Личный счёт обычно создаётся по событию user.registered; если события не было
        // (старый аккаунт, Kafka была недоступна) — создаём при первом запросе списка
        if (groupRepository.findByOwnerIdAndType(userId, GroupType.PERSONAL).isEmpty()) {
            ensurePersonalGroup(userId, userDirectory.baseCurrency(userId).orElse(DEFAULT_CURRENCY));
        }
        // Сначала личный счёт, потом общие группы по дате создания
        return memberRepository.findAllByUserId(userId).stream()
                .sorted(Comparator.<GroupMember, Boolean>comparing(m -> m.getFamilyGroup().getType() != GroupType.PERSONAL)
                        .thenComparing(m -> m.getFamilyGroup().getCreatedAt(),
                                Comparator.nullsLast(Comparator.<Instant>naturalOrder())))
                .map(m -> mapper.toResponse(m.getFamilyGroup(), m.getRole()))
                .toList();
    }

    @Override
    public GroupResponse create(UUID userId, CreateGroupRequest request) {
        ensureGroupLimit(userId);

        FamilyGroup group = new FamilyGroup();
        group.setName(request.name().trim());
        group.setDescription(request.description());
        group.setIcon(request.icon());
        group.setCurrency(request.currency());
        group.setHasIncome(request.hasIncome() == null || request.hasIncome());
        group.setOwnerId(userId);
        group.setInviteCode(inviteCodeGenerator.generateUnique());
        group.getMembers().add(newMember(group, userId, GroupRole.LEADER));

        groupRepository.save(group);
        return mapper.toResponse(group, GroupRole.LEADER);
    }

    @Override
    @Transactional(readOnly = true)
    public GroupResponse get(UUID groupId, UUID userId) {
        FamilyGroup group = findGroup(groupId);
        GroupMember me = requireMember(group, userId);
        return mapper.toResponse(group, me.getRole());
    }

    @Override
    public GroupResponse update(UUID groupId, UUID userId, UpdateGroupRequest request) {
        FamilyGroup group = findGroup(groupId);
        requireRole(group, userId, GroupRole.LEADER);
        requireActive(group);

        if (request.name() != null) group.setName(request.name().trim());
        if (request.description() != null) group.setDescription(request.description());
        if (request.icon() != null) group.setIcon(request.icon());
        // Смена валюты не пересчитывает старые суммы — это осознанное решение из API.md
        if (request.currency() != null) group.setCurrency(request.currency());
        if (request.hasIncome() != null) group.setHasIncome(request.hasIncome());

        // transactionservice сбросит закешированные валюту и настройки группы
        events.publishEvent(new BudgetEvents.GroupUpdated(groupId));
        return mapper.toResponse(group, GroupRole.LEADER);
    }

    @Override
    public void delete(UUID groupId, UUID userId) {
        FamilyGroup group = findGroup(groupId);
        requireRole(group, userId, GroupRole.LEADER);
        requireShared(group, "Личный счёт нельзя удалить");
        groupRepository.delete(group);
        // После коммита transactionservice удалит операции и запросы группы
        events.publishEvent(new BudgetEvents.GroupDeleted(groupId));
    }

    // ------------------------------------------------------ участники и коды

    @Override
    public GroupResponse join(UUID userId, String code) {
        String normalized = code.trim().toUpperCase(Locale.ROOT);
        FamilyGroup group = groupRepository.findByInviteCode(normalized)
                .orElseThrow(() -> ApiException.notFound("INVITE_NOT_FOUND", "Группа с таким кодом не найдена"));

        if (findMember(group, userId).isPresent()) {
            throw ApiException.conflict("ALREADY_MEMBER", "Вы уже состоите в этой группе");
        }
        requireShared(group, "К личному счёту нельзя присоединиться");
        if (group.isArchived()) {
            throw ApiException.conflict("GROUP_ARCHIVED", "Группа в архиве — вступить в неё нельзя");
        }
        ensureGroupLimit(userId);

        GroupMember member = memberRepository.save(newMember(group, userId, GroupRole.CHILD));
        group.getMembers().add(member);
        // TODO: событие group.member.joined — notificationservice уведомит лидера
        return mapper.toResponse(group, GroupRole.CHILD);
    }

    @Override
    public InviteCodeResponse regenerateInviteCode(UUID groupId, UUID userId) {
        FamilyGroup group = findGroup(groupId);
        requireRole(group, userId, GroupRole.LEADER);
        requireShared(group, "У личного счёта нет кода приглашения");
        requireActive(group);
        group.setInviteCode(inviteCodeGenerator.generateUnique());
        return new InviteCodeResponse(group.getInviteCode());
    }

    @Override
    public GroupResponse updateMember(UUID groupId, UUID actorId, UUID memberUserId, UpdateMemberRequest request) {
        FamilyGroup group = findGroup(groupId);
        GroupMember actor = requireRole(group, actorId, GroupRole.LEADER);
        requireShared(group, "В личном счёте нет других участников");
        requireActive(group);
        GroupMember target = findMember(group, memberUserId)
                .orElseThrow(() -> ApiException.notFound("MEMBER_NOT_FOUND", "Участник не найден"));

        if (request.isRoleSet()) {
            GroupRole newRole = request.getRole();
            if (newRole == null) {
                throw ApiException.badRequest("VALIDATION_ERROR", "Укажите роль");
            }
            if (target == actor) {
                throw ApiException.conflict("CANNOT_CHANGE_OWN_ROLE", "Нельзя изменить свою роль");
            }
            if (newRole == GroupRole.LEADER) {
                // Передача лидерства: прежний лидер становится родителем, в группе остаётся ровно один лидер
                actor.setRole(GroupRole.PARENT);
                group.setOwnerId(target.getUserId());
            }
            GroupRole oldRole = target.getRole();
            target.setRole(newRole);
            // transactionservice сбросит закешированные роли и проверит запросы участника
            events.publishEvent(new BudgetEvents.GroupMemberRoleChanged(groupId, target.getUserId(), newRole.name()));
            if (newRole == GroupRole.LEADER) {
                events.publishEvent(new BudgetEvents.GroupMemberRoleChanged(groupId, actor.getUserId(), GroupRole.PARENT.name()));
            }
            log.info("Роль участника {} в группе {}: {} -> {}", target.getUserId(), groupId, oldRole, newRole);
        }

        if (request.isMonthlyLimitSet()) {
            BigDecimal limit = request.getMonthlyLimit();
            if (limit != null && limit.signum() < 0) {
                throw ApiException.badRequest("VALIDATION_ERROR", "Лимит не может быть отрицательным");
            }
            target.setMonthlyLimit(limit);
        }

        return mapper.toResponse(group, actor.getRole());
    }

    @Override
    public void removeMember(UUID groupId, UUID actorId, UUID memberUserId) {
        FamilyGroup group = findGroup(groupId);
        requireRole(group, actorId, GroupRole.LEADER);
        requireShared(group, "В личном счёте нет других участников");
        GroupMember target = findMember(group, memberUserId)
                .orElseThrow(() -> ApiException.notFound("MEMBER_NOT_FOUND", "Участник не найден"));
        if (target.getRole() == GroupRole.LEADER) {
            throw ApiException.conflict("CANNOT_REMOVE_LEADER", "Лидера исключить нельзя");
        }
        removeFromGroup(group, target);
    }

    @Override
    public void leave(UUID groupId, UUID userId) {
        FamilyGroup group = findGroup(groupId);
        GroupMember me = requireMember(group, userId);
        requireShared(group, "Личный счёт нельзя покинуть");
        if (me.getRole() == GroupRole.LEADER) {
            throw ApiException.conflict("LEADER_CANNOT_LEAVE", "Передайте роль лидера или удалите группу");
        }
        removeFromGroup(group, me);
    }

    // ------------------------------------------------- лимиты по категориям

    @Override
    public Map<String, BigDecimal> setBudgets(UUID groupId, UUID userId, Map<String, BigDecimal> budgets) {
        FamilyGroup group = findGroup(groupId);
        requireRole(group, userId, GroupRole.LEADER, GroupRole.PARENT);
        requireActive(group);

        Map<String, BigDecimal> cleaned = new HashMap<>();
        if (budgets != null) {
            budgets.forEach((categoryId, limit) -> {
                if (categoryId == null || categoryId.isBlank() || categoryId.length() > MAX_CATEGORY_ID_LENGTH) {
                    throw ApiException.badRequest("VALIDATION_ERROR", "Некорректная категория: " + categoryId);
                }
                if (limit == null) {
                    return; // категория без значения не ограничена
                }
                if (limit.signum() < 0) {
                    throw ApiException.badRequest("VALIDATION_ERROR", "Лимит не может быть отрицательным");
                }
                cleaned.put(categoryId, limit);
            });
        }
        group.getBudgets().clear();
        group.getBudgets().putAll(cleaned);
        return mapper.budgets(group);
    }

    @Override
    public GroupResponse setMonthlyBudget(UUID groupId, UUID userId, BigDecimal amount) {
        FamilyGroup group = findGroup(groupId);
        GroupMember me = requireRole(group, userId, GroupRole.LEADER, GroupRole.PARENT);
        requireActive(group);
        if (amount != null && amount.signum() < 0) {
            throw ApiException.badRequest("VALIDATION_ERROR", "Бюджет не может быть отрицательным");
        }
        group.setMonthlyBudget(amount == null || amount.signum() == 0 ? null : amount);
        return mapper.toResponse(group, me.getRole());
    }

    // ----------------------------------------------------------- архив

    @Override
    public GroupResponse setArchived(UUID groupId, UUID userId, boolean archived) {
        FamilyGroup group = findGroup(groupId);
        requireRole(group, userId, GroupRole.LEADER);
        requireShared(group, "Личный счёт нельзя архивировать");
        if (group.isArchived() == archived) {
            return mapper.toResponse(group, GroupRole.LEADER);
        }
        if (!archived) {
            // Из архива группа снова занимает место в лимите — у каждого участника
            for (GroupMember m : group.getMembers()) {
                ensureGroupLimit(m.getUserId());
            }
        }
        group.setArchived(archived);
        events.publishEvent(new BudgetEvents.GroupUpdated(groupId));
        log.info("Группа {} {}", groupId, archived ? "перенесена в архив" : "возвращена из архива");
        return mapper.toResponse(group, GroupRole.LEADER);
    }

    // ------------------------------------------------- цели накоплений

    @Override
    @Transactional(readOnly = true)
    public List<GoalResponse> goals(UUID groupId, UUID userId) {
        FamilyGroup group = findGroup(groupId);
        requireMember(group, userId);
        return group.getGoals().stream().map(GroupResponseMapper::toGoal).toList();
    }

    @Override
    public GoalResponse createGoal(UUID groupId, UUID userId, CreateGoalRequest request) {
        FamilyGroup group = findGroup(groupId);
        requireRole(group, userId, GroupRole.LEADER, GroupRole.PARENT);
        requireActive(group);
        GroupGoal goal = new GroupGoal();
        goal.setFamilyGroup(group);
        goal.setTitle(request.title().trim());
        goal.setIcon(request.icon());
        goal.setTargetAmount(request.targetAmount());
        goal.setDeadline(request.deadline());
        goalRepository.save(goal);
        group.getGoals().add(goal);
        return GroupResponseMapper.toGoal(goal);
    }

    @Override
    public GoalResponse updateGoal(UUID groupId, UUID goalId, UUID userId, UpdateGoalRequest request) {
        GroupGoal goal = editableGoal(groupId, goalId, userId);
        if (request.title() != null) {
            if (request.title().isBlank()) {
                throw ApiException.badRequest("VALIDATION_ERROR", "Укажите, на что копите");
            }
            goal.setTitle(request.title().trim());
        }
        if (request.icon() != null) goal.setIcon(request.icon());
        if (request.targetAmount() != null) goal.setTargetAmount(request.targetAmount());
        if (Boolean.TRUE.equals(request.clearDeadline())) {
            goal.setDeadline(null);
        } else if (request.deadline() != null) {
            goal.setDeadline(request.deadline());
        }
        return GroupResponseMapper.toGoal(goal);
    }

    @Override
    public GoalResponse deposit(UUID groupId, UUID goalId, UUID userId, BigDecimal amount) {
        GroupGoal goal = editableGoal(groupId, goalId, userId);
        if (amount == null || amount.signum() == 0) {
            throw ApiException.badRequest("VALIDATION_ERROR", "Сумма не может быть нулевой");
        }
        BigDecimal saved = goal.getSavedAmount().add(amount);
        if (saved.signum() < 0) {
            throw ApiException.badRequest("NOT_ENOUGH_SAVED", "В копилке цели нет столько денег");
        }
        goal.setSavedAmount(saved);
        return GroupResponseMapper.toGoal(goal);
    }

    @Override
    public void deleteGoal(UUID groupId, UUID goalId, UUID userId) {
        GroupGoal goal = editableGoal(groupId, goalId, userId);
        goal.getFamilyGroup().getGoals().remove(goal);
        goalRepository.delete(goal);
    }

    // ---------------------------------------------------- личный счёт

    @Override
    public void ensurePersonalGroup(UUID userId, String currency) {
        if (groupRepository.findByOwnerIdAndType(userId, GroupType.PERSONAL).isPresent()) {
            return; // событие могло прийти повторно
        }
        FamilyGroup group = new FamilyGroup();
        group.setType(GroupType.PERSONAL);
        group.setName(PERSONAL_NAME);
        group.setDescription("Только ваши доходы и расходы");
        group.setIcon(PERSONAL_ICON);
        group.setCurrency(currency == null || currency.isBlank() ? DEFAULT_CURRENCY : currency);
        group.setOwnerId(userId);
        group.getMembers().add(newMember(group, userId, GroupRole.LEADER));
        groupRepository.save(group);
        log.info("Создан личный счёт {} пользователя {}", group.getId(), userId);
    }

    // ------------------------------------------------------- внутренние

    @Override
    @Transactional(readOnly = true)
    public MembershipResponse membership(UUID groupId, UUID userId) {
        GroupMember member = memberRepository.findByFamilyGroup_IdAndUserId(groupId, userId)
                .orElseThrow(() -> ApiException.notFound("MEMBER_NOT_FOUND", "Пользователь не состоит в группе"));
        return new MembershipResponse(member.getRole(), member.getMonthlyLimit());
    }

    @Override
    @Transactional(readOnly = true)
    public InternalGroupResponse internalGroup(UUID groupId) {
        return mapper.toInternal(findGroup(groupId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<UUID> groupIdsOfUser(UUID userId) {
        return memberRepository.findAllByUserId(userId).stream()
                .map(m -> m.getFamilyGroup().getId())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserMembership> membershipsOfUser(UUID userId) {
        return memberRepository.findAllByUserId(userId).stream()
                .map(m -> new UserMembership(m.getFamilyGroup().getId(), m.getRole(),
                        m.getFamilyGroup().getType() == GroupType.PERSONAL))
                .toList();
    }

    // ----------------------------------------------------------- события

    @Override
    public void removeUserEverywhere(UUID userId) {
        for (GroupMember member : memberRepository.findAllByUserId(userId)) {
            FamilyGroup group = member.getFamilyGroup();
            if (group.getType() == GroupType.PERSONAL) {
                groupRepository.delete(group);
                events.publishEvent(new BudgetEvents.GroupDeleted(group.getId()));
                continue;
            }
            if (member.getRole() == GroupRole.LEADER) {
                // Обычно лидер не может удалить аккаунт (authservice проверяет), но на всякий случай
                // передаём лидерство старшему по роли и стажу, а пустую группу удаляем
                Optional<GroupMember> successor = group.getMembers().stream()
                        .filter(m -> !m.getUserId().equals(userId))
                        .min(Comparator.comparing(GroupMember::getRole)
                                .thenComparing(GroupMember::getCreatedAt,
                                        Comparator.nullsLast(Comparator.<Instant>naturalOrder())));
                if (successor.isEmpty()) {
                    groupRepository.delete(group);
                    events.publishEvent(new BudgetEvents.GroupDeleted(group.getId()));
                    continue;
                }
                successor.get().setRole(GroupRole.LEADER);
                group.setOwnerId(successor.get().getUserId());
            }
            removeFromGroup(group, member);
        }
    }

    // ------------------------------------------------------------ helpers

    private FamilyGroup findGroup(UUID groupId) {
        return groupRepository.findById(groupId)
                .orElseThrow(() -> ApiException.notFound("GROUP_NOT_FOUND", "Группа не найдена"));
    }

    private Optional<GroupMember> findMember(FamilyGroup group, UUID userId) {
        return group.getMembers().stream().filter(m -> m.getUserId().equals(userId)).findFirst();
    }

    private GroupMember requireMember(FamilyGroup group, UUID userId) {
        return findMember(group, userId)
                .orElseThrow(() -> ApiException.forbidden("Вы не состоите в этой группе"));
    }

    private GroupMember requireRole(FamilyGroup group, UUID userId, GroupRole... allowed) {
        GroupMember member = requireMember(group, userId);
        if (!Arrays.asList(allowed).contains(member.getRole())) {
            throw ApiException.forbidden("Недостаточно прав для этого действия");
        }
        return member;
    }

    private void ensureGroupLimit(UUID userId) {
        if (memberRepository.countByUserIdAndFamilyGroup_TypeAndFamilyGroup_ArchivedFalse(userId, GroupType.SHARED)
                >= MAX_GROUPS_PER_USER) {
            throw ApiException.conflict("GROUP_LIMIT_REACHED",
                    "Можно состоять максимум в " + MAX_GROUPS_PER_USER + " группах");
        }
    }

    /** Личный счёт: без участников, приглашений, удаления и архива. */
    private static void requireShared(FamilyGroup group, String message) {
        if (group.getType() == GroupType.PERSONAL) {
            throw ApiException.conflict("PERSONAL_GROUP", message);
        }
    }

    /** Архивная группа доступна только для просмотра. */
    private static void requireActive(FamilyGroup group) {
        if (group.isArchived()) {
            throw ApiException.conflict("GROUP_ARCHIVED", "Группа в архиве — сначала верните её из архива");
        }
    }

    private GroupGoal editableGoal(UUID groupId, UUID goalId, UUID userId) {
        FamilyGroup group = findGroup(groupId);
        requireRole(group, userId, GroupRole.LEADER, GroupRole.PARENT);
        requireActive(group);
        return goalRepository.findByIdAndFamilyGroup_Id(goalId, groupId)
                .orElseThrow(() -> ApiException.notFound("GOAL_NOT_FOUND", "Цель не найдена"));
    }

    /**
     * Удаляем явно через репозиторий, а не только из коллекции: orphanRemoval срабатывает лишь при полном flush,
     * и запрос в той же транзакции ещё видел бы удалённого участника.
     */
    private void removeFromGroup(FamilyGroup group, GroupMember member) {
        group.getMembers().remove(member);
        memberRepository.delete(member);
        // transactionservice отменит pending-запросы ушедшего участника
        events.publishEvent(new BudgetEvents.GroupMemberRemoved(group.getId(), member.getUserId()));
    }

    private GroupMember newMember(FamilyGroup group, UUID userId, GroupRole role) {
        GroupMember member = new GroupMember();
        member.setFamilyGroup(group);
        member.setUserId(userId);
        member.setRole(role);
        member.setStatus(MemberStatus.ACTIVE);
        return member;
    }
}

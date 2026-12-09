package org.budget.groupservice.service;

import lombok.RequiredArgsConstructor;
import org.budget.groupservice.client.UserDirectory;
import org.budget.groupservice.dto.response.GroupResponses.*;
import org.budget.groupservice.model.FamilyGroup;
import org.budget.groupservice.model.GroupGoal;
import org.budget.groupservice.model.GroupMember;
import org.budget.groupservice.model.GroupType;
import org.budget.groupservice.model.GroupRole;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.*;

@Component
@RequiredArgsConstructor
public class GroupResponseMapper {
    private static final Comparator<GroupMember> BY_ROLE_THEN_JOINED =
            Comparator.comparing(GroupMember::getRole)
                    .thenComparing(m -> m.getCreatedAt(), Comparator.nullsLast(Comparator.naturalOrder()));

    private final UserDirectory userDirectory;

    /** @param viewerRole роль того, кто смотрит: от неё зависит, виден ли inviteCode */
    public GroupResponse toResponse(FamilyGroup group, GroupRole viewerRole) {
        List<GroupMember> members = group.getMembers().stream().sorted(BY_ROLE_THEN_JOINED).toList();
        Map<UUID, UserSummary> users = userDirectory.findByIds(members.stream().map(GroupMember::getUserId).toList());

        List<MemberResponse> memberResponses = members.stream()
                .map(m -> new MemberResponse(m.getUserId(), m.getRole(), m.getCreatedAt(), m.getMonthlyLimit(),
                        users.get(m.getUserId())))
                .toList();

        // Код приглашения видят взрослые; у личного счёта и архивной группы его нет
        boolean canSeeInvite = (viewerRole == GroupRole.LEADER || viewerRole == GroupRole.PARENT)
                && group.getType() == GroupType.SHARED && !group.isArchived();
        return new GroupResponse(
                group.getId(),
                group.getName(),
                group.getDescription(),
                group.getIcon(),
                group.getCurrency(),
                group.getOwnerId(),
                canSeeInvite ? group.getInviteCode() : null,
                group.getCreatedAt(),
                new TreeMap<>(group.getBudgets()),
                memberResponses,
                viewerRole,
                group.getType(),
                group.isHasIncome(),
                group.getMonthlyBudget(),
                group.isArchived(),
                group.getGoals().stream().map(GroupResponseMapper::toGoal).toList());
    }

    public static GoalResponse toGoal(GroupGoal g) {
        return new GoalResponse(g.getId(), g.getTitle(), g.getIcon(), g.getTargetAmount(), g.getSavedAmount(),
                g.getDeadline(), g.getCreatedAt());
    }

    public InternalGroupResponse toInternal(FamilyGroup group) {
        return new InternalGroupResponse(group.getId(), group.getName(), group.getCurrency(), group.getOwnerId(),
                group.isHasIncome(), group.isArchived(), group.getType() == GroupType.PERSONAL);
    }

    public Map<String, BigDecimal> budgets(FamilyGroup group) {
        return new TreeMap<>(group.getBudgets());
    }
}

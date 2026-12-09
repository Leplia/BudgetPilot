package org.budget.groupservice.service;

import org.budget.groupservice.dto.request.GoalRequests.CreateGoalRequest;
import org.budget.groupservice.dto.request.GoalRequests.UpdateGoalRequest;
import org.budget.groupservice.dto.response.GroupResponses.GoalResponse;
import org.budget.groupservice.dto.request.CreateGroupRequest;
import org.budget.groupservice.dto.request.UpdateGroupRequest;
import org.budget.groupservice.dto.request.UpdateMemberRequest;
import org.budget.groupservice.dto.response.GroupResponses.GroupResponse;
import org.budget.groupservice.dto.response.GroupResponses.InternalGroupResponse;
import org.budget.groupservice.dto.response.GroupResponses.InviteCodeResponse;
import org.budget.groupservice.dto.response.GroupResponses.MembershipResponse;
import org.budget.groupservice.dto.response.GroupResponses.UserMembership;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface GroupService {

    List<GroupResponse> myGroups(UUID userId);

    GroupResponse create(UUID userId, CreateGroupRequest request);

    GroupResponse get(UUID groupId, UUID userId);

    GroupResponse update(UUID groupId, UUID userId, UpdateGroupRequest request);

    void delete(UUID groupId, UUID userId);

    GroupResponse join(UUID userId, String code);

    InviteCodeResponse regenerateInviteCode(UUID groupId, UUID userId);

    GroupResponse updateMember(UUID groupId, UUID actorId, UUID memberUserId, UpdateMemberRequest request);

    void removeMember(UUID groupId, UUID actorId, UUID memberUserId);

    void leave(UUID groupId, UUID userId);

    Map<String, BigDecimal> setBudgets(UUID groupId, UUID userId, Map<String, BigDecimal> budgets);

    /** Общий бюджет на месяц; null — убрать. */
    GroupResponse setMonthlyBudget(UUID groupId, UUID userId, BigDecimal amount);

    /** Архивировать (true) или вернуть из архива (false). */
    GroupResponse setArchived(UUID groupId, UUID userId, boolean archived);

    // ---- цели накоплений ----

    List<GoalResponse> goals(UUID groupId, UUID userId);

    GoalResponse createGoal(UUID groupId, UUID userId, CreateGoalRequest request);

    GoalResponse updateGoal(UUID groupId, UUID goalId, UUID userId, UpdateGoalRequest request);

    /** Положить (amount > 0) или забрать (amount < 0) деньги из копилки. */
    GoalResponse deposit(UUID groupId, UUID goalId, UUID userId, BigDecimal amount);

    void deleteGoal(UUID groupId, UUID goalId, UUID userId);

    // ---- личный счёт ----

    /** Создаёт личный счёт, если его ещё нет (событие user.registered или первый запрос списка групп). */
    void ensurePersonalGroup(UUID userId, String currency);

    // ---- внутренние эндпоинты ----

    MembershipResponse membership(UUID groupId, UUID userId);

    InternalGroupResponse internalGroup(UUID groupId);

    List<UUID> groupIdsOfUser(UUID userId);

    /** Группы пользователя с его ролью (authservice проверяет, лидер ли он где-нибудь). */
    List<UserMembership> membershipsOfUser(UUID userId);

    // ---- события ----

    /** user.deleted: убрать пользователя из всех групп; лидерство переходит другому участнику. */
    void removeUserEverywhere(UUID userId);
}

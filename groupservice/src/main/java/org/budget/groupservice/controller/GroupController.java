package org.budget.groupservice.controller;

import org.budget.groupservice.dto.request.GoalRequests.CreateGoalRequest;
import org.budget.groupservice.dto.request.GoalRequests.DepositRequest;
import org.budget.groupservice.dto.request.GoalRequests.MonthlyBudgetRequest;
import org.budget.groupservice.dto.request.GoalRequests.UpdateGoalRequest;
import org.budget.groupservice.dto.response.GroupResponses.GoalResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.budget.groupservice.dto.request.CreateGroupRequest;
import org.budget.groupservice.dto.request.JoinGroupRequest;
import org.budget.groupservice.dto.request.UpdateGroupRequest;
import org.budget.groupservice.dto.request.UpdateMemberRequest;
import org.budget.groupservice.dto.response.GroupResponses.GroupResponse;
import org.budget.groupservice.dto.response.GroupResponses.InviteCodeResponse;
import org.budget.groupservice.service.GroupService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Публичный API групп. Пользователь берётся из заголовка X-User-Id, который ставит gateway. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/groups")
public class GroupController {
    private static final String USER_HEADER = "X-User-Id";

    private final GroupService groupService;

    @GetMapping
    public List<GroupResponse> myGroups(@RequestHeader(USER_HEADER) UUID userId) {
        return groupService.myGroups(userId);
    }

    @PostMapping
    public ResponseEntity<GroupResponse> create(@RequestHeader(USER_HEADER) UUID userId,
                                                @Valid @RequestBody CreateGroupRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(groupService.create(userId, request));
    }

    @PostMapping("/join")
    public GroupResponse join(@RequestHeader(USER_HEADER) UUID userId, @Valid @RequestBody JoinGroupRequest request) {
        return groupService.join(userId, request.code());
    }

    @GetMapping("/{groupId}")
    public GroupResponse get(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID groupId) {
        return groupService.get(groupId, userId);
    }

    @PatchMapping("/{groupId}")
    public GroupResponse update(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID groupId,
                                @Valid @RequestBody UpdateGroupRequest request) {
        return groupService.update(groupId, userId, request);
    }

    @DeleteMapping("/{groupId}")
    public ResponseEntity<Void> delete(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID groupId) {
        groupService.delete(groupId, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{groupId}/invite-code")
    public InviteCodeResponse regenerateInviteCode(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID groupId) {
        return groupService.regenerateInviteCode(groupId, userId);
    }

    @PatchMapping("/{groupId}/members/{memberUserId}")
    public GroupResponse updateMember(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID groupId,
                                      @PathVariable UUID memberUserId, @RequestBody UpdateMemberRequest request) {
        return groupService.updateMember(groupId, userId, memberUserId, request);
    }

    @DeleteMapping("/{groupId}/members/{memberUserId}")
    public ResponseEntity<Void> removeMember(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID groupId,
                                             @PathVariable UUID memberUserId) {
        groupService.removeMember(groupId, userId, memberUserId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{groupId}/leave")
    public ResponseEntity<Void> leave(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID groupId) {
        groupService.leave(groupId, userId);
        return ResponseEntity.noContent().build();
    }

    /** Заменяет все месячные лимиты: { "food": 30000, "cafe": 4000 } */
    @PutMapping("/{groupId}/budgets")
    public Map<String, BigDecimal> setBudgets(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID groupId,
                                              @RequestBody Map<String, BigDecimal> budgets) {
        return groupService.setBudgets(groupId, userId, budgets);
    }

    /** Общий бюджет на месяц: { "amount": 1500 }; null или 0 — убрать. */
    @PutMapping("/{groupId}/monthly-budget")
    public GroupResponse setMonthlyBudget(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID groupId,
                                          @Valid @RequestBody MonthlyBudgetRequest request) {
        return groupService.setMonthlyBudget(groupId, userId, request.amount());
    }

    @PostMapping("/{groupId}/archive")
    public GroupResponse archive(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID groupId) {
        return groupService.setArchived(groupId, userId, true);
    }

    @PostMapping("/{groupId}/unarchive")
    public GroupResponse unarchive(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID groupId) {
        return groupService.setArchived(groupId, userId, false);
    }

    // ---- цели накоплений ----

    @GetMapping("/{groupId}/goals")
    public List<GoalResponse> goals(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID groupId) {
        return groupService.goals(groupId, userId);
    }

    @PostMapping("/{groupId}/goals")
    public ResponseEntity<GoalResponse> createGoal(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID groupId,
                                                   @Valid @RequestBody CreateGoalRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(groupService.createGoal(groupId, userId, request));
    }

    @PatchMapping("/{groupId}/goals/{goalId}")
    public GoalResponse updateGoal(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID groupId,
                                   @PathVariable UUID goalId, @Valid @RequestBody UpdateGoalRequest request) {
        return groupService.updateGoal(groupId, goalId, userId, request);
    }

    /** { "amount": 50 } — отложить, { "amount": -20 } — забрать. */
    @PostMapping("/{groupId}/goals/{goalId}/deposit")
    public GoalResponse deposit(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID groupId,
                                @PathVariable UUID goalId, @Valid @RequestBody DepositRequest request) {
        return groupService.deposit(groupId, goalId, userId, request.amount());
    }

    @DeleteMapping("/{groupId}/goals/{goalId}")
    public ResponseEntity<Void> deleteGoal(@RequestHeader(USER_HEADER) UUID userId, @PathVariable UUID groupId,
                                           @PathVariable UUID goalId) {
        groupService.deleteGoal(groupId, goalId, userId);
        return ResponseEntity.noContent().build();
    }
}

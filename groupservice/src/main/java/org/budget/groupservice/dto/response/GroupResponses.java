package org.budget.groupservice.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.budget.groupservice.model.GroupRole;
import org.budget.groupservice.model.GroupType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Ответы публичного и внутреннего API groupservice. */
public final class GroupResponses {
    private GroupResponses() {
    }

    /** Группа целиком. inviteCode отдаётся только leader и parent, myRole — роль текущего пользователя. */
    public record GroupResponse(
            UUID id,
            String name,
            String description,
            String icon,
            String currency,
            UUID ownerId,
            @JsonInclude(JsonInclude.Include.NON_NULL) String inviteCode,
            Instant createdAt,
            Map<String, BigDecimal> budgets,
            List<MemberResponse> members,
            GroupRole myRole,
            GroupType type,
            boolean hasIncome,
            BigDecimal monthlyBudget,
            boolean archived,
            List<GoalResponse> goals
    ) {
    }

    /** Цель накоплений группы. */
    public record GoalResponse(UUID id, String title, String icon, BigDecimal targetAmount, BigDecimal savedAmount,
                               LocalDate deadline, Instant createdAt) {
    }

    /** user — имя и аватар из authservice; пока сервисы не соединены, приходит null. */
    public record MemberResponse(
            UUID userId,
            GroupRole role,
            Instant joinedAt,
            BigDecimal monthlyLimit,
            UserSummary user
    ) {
    }

    public record UserSummary(String firstName, String lastName, String email, String avatarColor) {
    }

    public record InviteCodeResponse(String inviteCode) {
    }

    public record MembershipResponse(GroupRole role, BigDecimal monthlyLimit) {
    }

    /** Сведения о группе для других сервисов (gRPC GetGroupInfo). */
    public record InternalGroupResponse(UUID id, String name, String currency, UUID ownerId, boolean hasIncome,
                                        boolean archived, boolean personal) {
    }

    /** Группа пользователя с его ролью (gRPC ListUserMemberships). */
    public record UserMembership(UUID groupId, GroupRole role, boolean personal) {
    }
}

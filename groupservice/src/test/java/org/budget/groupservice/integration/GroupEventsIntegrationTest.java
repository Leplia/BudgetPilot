package org.budget.groupservice.integration;

import io.grpc.Status;
import org.budget.commonaudit.events.BudgetEvents;
import org.budget.grpc.group.GetGroupInfoRequest;
import org.budget.grpc.group.Role;
import org.budget.grpc.group.UserMembership;
import org.budget.grpc.group.UserRequest;
import org.budget.groupservice.events.UserEventsListener;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Связь с другими сервисами: события group.* (Kafka), обработка user.deleted, gRPC ListUserMemberships. */
@RecordApplicationEvents
class GroupEventsIntegrationTest extends AbstractGroupIntegrationTest {

    @Autowired
    private ApplicationEvents applicationEvents;
    @Autowired
    private UserEventsListener userEventsListener;

    @Test
    @DisplayName("DELETE /groups/{id} публикует group.deleted")
    void deleteGroup_publishesGroupDeleted() throws Exception {
        UUID groupId = familyGroup();

        mockMvc.perform(delete("/api/v1/groups/{id}", groupId).header(USER_HEADER, leader))
                .andExpect(status().isNoContent());

        assertThat(applicationEvents.stream(BudgetEvents.GroupDeleted.class))
                .containsExactly(new BudgetEvents.GroupDeleted(groupId));
    }

    @Test
    @DisplayName("Исключение и выход участника публикуют group.member.removed")
    void removeAndLeave_publishMemberRemoved() throws Exception {
        UUID groupId = familyGroup();

        mockMvc.perform(delete("/api/v1/groups/{g}/members/{u}", groupId, child).header(USER_HEADER, leader))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/v1/groups/{g}/leave", groupId).header(USER_HEADER, parent))
                .andExpect(status().isNoContent());

        assertThat(applicationEvents.stream(BudgetEvents.GroupMemberRemoved.class))
                .containsExactly(new BudgetEvents.GroupMemberRemoved(groupId, child),
                        new BudgetEvents.GroupMemberRemoved(groupId, parent));
    }

    @Test
    @DisplayName("gRPC ListUserMemberships: группы пользователя с ролью")
    void memberships() throws Exception {
        UUID family = familyGroup();
        UUID own = createGroup(child, "Копилка ребёнка");

        assertThat(grpc().listUserMemberships(UserRequest.newBuilder().setUserId(child.toString()).build())
                .getMembershipsList())
                .extracting(UserMembership::getGroupId, UserMembership::getRole)
                .containsExactlyInAnyOrder(tuple(family.toString(), Role.CHILD), tuple(own.toString(), Role.LEADER));
        assertThat(grpc().listUserMemberships(UserRequest.newBuilder()
                .setUserId(UUID.randomUUID().toString()).build()).getMembershipsCount()).isZero();
    }

    @Test
    @DisplayName("Смена роли публикует group.member.role_changed, передача лидерства — два события")
    void roleChange_publishesRoleChanged() throws Exception {
        UUID groupId = familyGroup();

        patchMember(groupId, leader, child, "{\"role\":\"parent\"}").andExpect(status().isOk());
        patchMember(groupId, leader, parent, "{\"role\":\"leader\"}").andExpect(status().isOk());

        // familyGroup() уже повысил участника до родителя, поэтому проверяем последние события
        assertThat(applicationEvents.stream(BudgetEvents.GroupMemberRoleChanged.class)).endsWith(
                new BudgetEvents.GroupMemberRoleChanged(groupId, child, "PARENT"),
                new BudgetEvents.GroupMemberRoleChanged(groupId, parent, "LEADER"),
                new BudgetEvents.GroupMemberRoleChanged(groupId, leader, "PARENT"));
    }

    @Test
    @DisplayName("user.deleted: пользователь пропадает из групп")
    void userDeleted_removesMemberships() throws Exception {
        UUID groupId = familyGroup();

        userEventsListener.onUserDeleted(new BudgetEvents.UserDeleted(child));

        assertGrpcError(() -> membership(groupId, child), Status.Code.NOT_FOUND);
        mockMvc.perform(get("/api/v1/groups/{id}", groupId).header(USER_HEADER, leader))
                .andExpect(jsonPath("$.members", hasSize(2)));
        assertThat(applicationEvents.stream(BudgetEvents.GroupMemberRemoved.class))
                .contains(new BudgetEvents.GroupMemberRemoved(groupId, child));
    }

    @Test
    @DisplayName("user.deleted для лидера: лидерство переходит родителю, пустая группа удаляется")
    void userDeleted_leader() throws Exception {
        UUID family = familyGroup();
        UUID solo = createGroup(leader, "Личный бюджет");

        userEventsListener.onUserDeleted(new BudgetEvents.UserDeleted(leader));

        mockMvc.perform(get("/api/v1/groups/{id}", family).header(USER_HEADER, parent))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ownerId").value(parent.toString()))
                .andExpect(jsonPath("$.myRole").value("leader"));
        assertGrpcError(() -> grpc().getGroupInfo(GetGroupInfoRequest.newBuilder().setGroupId(solo.toString()).build()),
                Status.Code.NOT_FOUND);
        assertThat(applicationEvents.stream(BudgetEvents.GroupDeleted.class))
                .containsExactly(new BudgetEvents.GroupDeleted(solo));
    }
}

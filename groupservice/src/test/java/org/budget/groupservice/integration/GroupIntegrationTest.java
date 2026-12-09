package org.budget.groupservice.integration;

import com.jayway.jsonpath.JsonPath;
import io.grpc.Status;
import org.budget.grpc.group.GetGroupInfoRequest;
import org.budget.grpc.group.GroupInfo;
import org.budget.grpc.group.Role;
import org.budget.grpc.group.UserRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GroupIntegrationTest extends AbstractGroupIntegrationTest {

    // ---------------------------------------------------------------- группы

    @Test
    @DisplayName("POST /groups: создатель становится лидером, генерируется код приглашения")
    void create_makesCreatorLeader() throws Exception {
        createGroupRaw(leader, "Семья Ивановых")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Семья Ивановых"))
                .andExpect(jsonPath("$.currency").value("RUB"))
                .andExpect(jsonPath("$.ownerId").value(leader.toString()))
                .andExpect(jsonPath("$.myRole").value("leader"))
                .andExpect(jsonPath("$.inviteCode", matchesPattern("[A-Z2-9]{8}")))
                .andExpect(jsonPath("$.members", hasSize(1)))
                .andExpect(jsonPath("$.members[0].role").value("leader"))
                .andExpect(jsonPath("$.members[0].joinedAt").isNotEmpty())
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
    }

    @Test
    @DisplayName("POST /groups: без названия → 400, без X-User-Id → 401")
    void create_validation() throws Exception {
        mockMvc.perform(post("/api/v1/groups").header(USER_HEADER, leader)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"currency\":\"RUB\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
        mockMvc.perform(post("/api/v1/groups")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"X\",\"currency\":\"RUB\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Лимит 5 групп: шестая группа и вступление в шестую → 409 GROUP_LIMIT_REACHED")
    void groupLimit() throws Exception {
        for (int i = 1; i <= 5; i++) {
            createGroup(leader, "Группа " + i);
        }
        createGroupRaw(leader, "Шестая").andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("GROUP_LIMIT_REACHED"));

        UUID other = createGroup(parent, "Чужая");
        join(leader, inviteCode(other, parent)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("GROUP_LIMIT_REACHED"));

        // 5 общих групп + личный счёт, который в лимит не входит
        mockMvc.perform(get("/api/v1/groups").header(USER_HEADER, leader))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(6)))
                .andExpect(jsonPath("$[0].type").value("personal"));
    }

    @Test
    @DisplayName("PATCH /groups/{id}: лидер меняет название и валюту, ребёнок — 403")
    void update_onlyLeader() throws Exception {
        UUID groupId = familyGroup();
        mockMvc.perform(patch("/api/v1/groups/{id}", groupId).header(USER_HEADER, leader)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Новая\",\"currency\":\"EUR\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Новая"))
                .andExpect(jsonPath("$.currency").value("EUR"))
                .andExpect(jsonPath("$.description").value("Семейный бюджет"));
        mockMvc.perform(patch("/api/v1/groups/{id}", groupId).header(USER_HEADER, child)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Взлом\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("DELETE /groups/{id}: родитель — 403, лидер удаляет, потом 404")
    void delete_onlyLeader() throws Exception {
        UUID groupId = familyGroup();
        mockMvc.perform(delete("/api/v1/groups/{id}", groupId).header(USER_HEADER, parent))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/groups/{id}", groupId).header(USER_HEADER, leader))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/groups/{id}", groupId).header(USER_HEADER, leader))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("GROUP_NOT_FOUND"));
    }

    @Test
    @DisplayName("GET /groups/{id}: не участник — 403")
    void get_nonMemberForbidden() throws Exception {
        UUID groupId = createGroup(leader, "Семья");
        mockMvc.perform(get("/api/v1/groups/{id}", groupId).header(USER_HEADER, UUID.randomUUID()))
                .andExpect(status().isForbidden());
    }

    // --------------------------------------------------- вступление и коды

    @Test
    @DisplayName("POST /groups/join: вступивший получает роль child и не видит код приглашения")
    void join_asChild_withoutInviteCode() throws Exception {
        UUID groupId = createGroup(leader, "Семья");
        String code = inviteCode(groupId, leader);

        join(child, code.toLowerCase())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myRole").value("child"))
                .andExpect(jsonPath("$.inviteCode").doesNotExist())
                .andExpect(jsonPath("$.members", hasSize(2)));

        join(child, code).andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("ALREADY_MEMBER"));
        join(parent, "NOPE1234").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("INVITE_NOT_FOUND"));
    }

    @Test
    @DisplayName("POST /groups/{id}/invite-code: новый код работает, старый — нет")
    void regenerateInviteCode() throws Exception {
        UUID groupId = createGroup(leader, "Семья");
        String oldCode = inviteCode(groupId, leader);
        String body = mockMvc.perform(post("/api/v1/groups/{id}/invite-code", groupId).header(USER_HEADER, leader))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String newCode = JsonPath.read(body, "$.inviteCode");

        join(child, oldCode).andExpect(status().isNotFound());
        join(child, newCode).andExpect(status().isOk());
    }

    // ----------------------------------------------------------- участники

    @Test
    @DisplayName("Передача лидерства: прежний лидер становится parent, меняется ownerId")
    void transferLeadership() throws Exception {
        UUID groupId = familyGroup();
        patchMember(groupId, leader, parent, "{\"role\":\"leader\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ownerId").value(parent.toString()))
                .andExpect(jsonPath("$.myRole").value("parent"))
                .andExpect(jsonPath("$.members[?(@.role == 'leader')]", hasSize(1)))
                .andExpect(jsonPath("$.members[?(@.role == 'leader')].userId", contains(parent.toString())));
    }

    @Test
    @DisplayName("PATCH участника: свою роль менять нельзя, не лидер — 403")
    void updateMember_rules() throws Exception {
        UUID groupId = familyGroup();
        patchMember(groupId, leader, leader, "{\"role\":\"child\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("CANNOT_CHANGE_OWN_ROLE"));
        patchMember(groupId, parent, child, "{\"role\":\"parent\"}")
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Лимит ребёнку: ставится, снимается через null, отрицательный → 400")
    void monthlyLimit() throws Exception {
        UUID groupId = familyGroup();
        patchMember(groupId, leader, child, "{\"monthlyLimit\":5000}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.members[?(@.userId == '%s')].monthlyLimit".formatted(child), contains(5000)));
        assertThat(membership(groupId, child).getRole()).isEqualTo(Role.CHILD);
        assertThat(new BigDecimal(membership(groupId, child).getMonthlyLimit())).isEqualByComparingTo("5000");

        patchMember(groupId, leader, child, "{\"monthlyLimit\":null}").andExpect(status().isOk());
        assertThat(membership(groupId, child).hasMonthlyLimit()).isFalse();

        patchMember(groupId, leader, child, "{\"monthlyLimit\":-1}").andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Исключение: лидер исключает ребёнка, лидера исключить нельзя")
    void removeMember() throws Exception {
        UUID groupId = familyGroup();
        mockMvc.perform(delete("/api/v1/groups/{g}/members/{u}", groupId, leader).header(USER_HEADER, leader))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("CANNOT_REMOVE_LEADER"));
        mockMvc.perform(delete("/api/v1/groups/{g}/members/{u}", groupId, child).header(USER_HEADER, leader))
                .andExpect(status().isNoContent());
        assertGrpcError(() -> membership(groupId, child), Status.Code.NOT_FOUND);
    }

    @Test
    @DisplayName("Выход из группы: лидеру 409 с подсказкой, ребёнок выходит")
    void leave() throws Exception {
        UUID groupId = familyGroup();
        mockMvc.perform(post("/api/v1/groups/{g}/leave", groupId).header(USER_HEADER, leader))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Передайте роль лидера или удалите группу"));
        mockMvc.perform(post("/api/v1/groups/{g}/leave", groupId).header(USER_HEADER, child))
                .andExpect(status().isNoContent());
        // Остался только личный счёт
        mockMvc.perform(get("/api/v1/groups").header(USER_HEADER, child))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].type").value("personal"));
    }

    // ------------------------------------------------------ лимиты категорий

    @Test
    @DisplayName("PUT /budgets: родитель заменяет все лимиты, ребёнок — 403, минус — 400")
    void budgets() throws Exception {
        UUID groupId = familyGroup();
        mockMvc.perform(put("/api/v1/groups/{g}/budgets", groupId).header(USER_HEADER, parent)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"food\":30000,\"cafe\":4000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.food").value(30000))
                .andExpect(jsonPath("$.cafe").value(4000));

        // Замена целиком: cafe пропадает
        mockMvc.perform(put("/api/v1/groups/{g}/budgets", groupId).header(USER_HEADER, leader)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"home\":42000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.home").value(42000))
                .andExpect(jsonPath("$.cafe").doesNotExist());
        mockMvc.perform(get("/api/v1/groups/{g}", groupId).header(USER_HEADER, child))
                .andExpect(jsonPath("$.budgets.home").value(42000));

        mockMvc.perform(put("/api/v1/groups/{g}/budgets", groupId).header(USER_HEADER, child)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"fun\":100}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/groups/{g}/budgets", groupId).header(USER_HEADER, leader)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"fun\":-5}"))
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------ внутренние

    @Test
    @DisplayName("gRPC: сведения о группе, группы пользователя, NOT_FOUND для чужого и несуществующей группы")
    void grpcEndpoints() throws Exception {
        UUID groupId = familyGroup();
        GroupInfo info = grpc().getGroupInfo(GetGroupInfoRequest.newBuilder().setGroupId(groupId.toString()).build());
        assertThat(info.getCurrency()).isEqualTo("RUB");
        assertThat(info.getOwnerId()).isEqualTo(leader.toString());
        assertThat(grpc().listUserGroupIds(UserRequest.newBuilder().setUserId(child.toString()).build())
                .getGroupIdsList()).containsExactly(groupId.toString());

        assertGrpcError(() -> membership(groupId, UUID.randomUUID()), Status.Code.NOT_FOUND);
        assertGrpcError(() -> grpc().getGroupInfo(GetGroupInfoRequest.newBuilder()
                .setGroupId(UUID.randomUUID().toString()).build()), Status.Code.NOT_FOUND);
        assertGrpcError(() -> grpc().getGroupInfo(GetGroupInfoRequest.newBuilder()
                .setGroupId("not-a-uuid").build()), Status.Code.INVALID_ARGUMENT);
    }
}

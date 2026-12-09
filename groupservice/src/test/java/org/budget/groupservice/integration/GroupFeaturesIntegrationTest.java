package org.budget.groupservice.integration;

import com.jayway.jsonpath.JsonPath;
import org.budget.commonaudit.events.BudgetEvents;
import org.budget.grpc.group.GetGroupInfoRequest;
import org.budget.grpc.group.GroupInfo;
import org.budget.grpc.group.UserRequest;
import org.budget.groupservice.events.UserEventsListener;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Личный счёт, группы без доходов, общий бюджет, архив и цели накоплений. */
class GroupFeaturesIntegrationTest extends AbstractGroupIntegrationTest {

    @Autowired
    private UserEventsListener userEvents;

    private UUID personalOf(UUID userId) throws Exception {
        String body = mockMvc.perform(get("/api/v1/groups").header(USER_HEADER, userId))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<String> ids = JsonPath.read(body, "$[?(@.type == 'personal')].id");
        return UUID.fromString(ids.get(0));
    }

    // ---------------------------------------------------------- личный счёт

    @Test
    @DisplayName("Личный счёт создаётся по user.registered один раз и идёт первым в списке")
    void personalGroup_createdOnRegistration() throws Exception {
        UUID user = UUID.randomUUID();
        userEvents.onUserRegistered(new BudgetEvents.UserRegistered(user, "EUR"));
        userEvents.onUserRegistered(new BudgetEvents.UserRegistered(user, "EUR")); // повторная доставка
        createGroup(user, "Семья");

        mockMvc.perform(get("/api/v1/groups").header(USER_HEADER, user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].type").value("personal"))
                .andExpect(jsonPath("$[0].name").value("Личный счёт"))
                .andExpect(jsonPath("$[0].currency").value("EUR"))
                .andExpect(jsonPath("$[0].myRole").value("leader"))
                .andExpect(jsonPath("$[0].inviteCode").doesNotExist())
                .andExpect(jsonPath("$[1].type").value("shared"));
    }

    @Test
    @DisplayName("Без события личный счёт создаётся при первом запросе списка (валюта по умолчанию)")
    void personalGroup_lazyFallback() throws Exception {
        mockMvc.perform(get("/api/v1/groups").header(USER_HEADER, leader))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].type").value("personal"))
                .andExpect(jsonPath("$[0].currency").value("BYN"));
    }

    @Test
    @DisplayName("Личный счёт: нельзя удалить, покинуть, архивировать, сменить код и вступить → 409 PERSONAL_GROUP")
    void personalGroup_restrictions() throws Exception {
        UUID personal = personalOf(leader);
        mockMvc.perform(delete("/api/v1/groups/{g}", personal).header(USER_HEADER, leader))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("PERSONAL_GROUP"));
        mockMvc.perform(post("/api/v1/groups/{g}/leave", personal).header(USER_HEADER, leader))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("PERSONAL_GROUP"));
        mockMvc.perform(post("/api/v1/groups/{g}/archive", personal).header(USER_HEADER, leader))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("PERSONAL_GROUP"));
        mockMvc.perform(post("/api/v1/groups/{g}/invite-code", personal).header(USER_HEADER, leader))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("PERSONAL_GROUP"));
        // Чужой личный счёт не виден
        mockMvc.perform(get("/api/v1/groups/{g}", personal).header(USER_HEADER, parent))
                .andExpect(status().isForbidden());
        // Переименовать и сменить валюту можно
        mockMvc.perform(patch("/api/v1/groups/{g}", personal).header(USER_HEADER, leader)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Мои деньги\",\"currency\":\"USD\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Мои деньги"));
    }

    @Test
    @DisplayName("gRPC: личный счёт помечен personal и не мешает authservice (лидерство в нём не считается)")
    void personalGroup_grpc() throws Exception {
        UUID personal = personalOf(leader);
        GroupInfo info = grpc().getGroupInfo(GetGroupInfoRequest.newBuilder().setGroupId(personal.toString()).build());
        assertThat(info.getPersonal()).isTrue();
        assertThat(info.getHasIncome()).isTrue();
        var memberships = grpc().listUserMemberships(UserRequest.newBuilder().setUserId(leader.toString()).build())
                .getMembershipsList();
        assertThat(memberships).hasSize(1);
        assertThat(memberships.get(0).getPersonal()).isTrue();
    }

    @Test
    @DisplayName("user.deleted удаляет личный счёт пользователя")
    void personalGroup_removedWithUser() throws Exception {
        UUID personal = personalOf(child);
        userEvents.onUserDeleted(new BudgetEvents.UserDeleted(child));
        mockMvc.perform(get("/api/v1/groups/{g}", personal).header(USER_HEADER, child))
                .andExpect(status().isNotFound());
    }

    // ------------------------------------------------ доходы и общий бюджет

    @Test
    @DisplayName("Группа без доходов: флаг при создании и смене, попадает в gRPC GroupInfo")
    void hasIncome() throws Exception {
        String body = mockMvc.perform(post("/api/v1/groups").header(USER_HEADER, leader)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ремонт\",\"currency\":\"BYN\",\"hasIncome\":false}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.hasIncome").value(false))
                .andReturn().getResponse().getContentAsString();
        UUID groupId = UUID.fromString(JsonPath.read(body, "$.id"));
        assertThat(grpc().getGroupInfo(GetGroupInfoRequest.newBuilder().setGroupId(groupId.toString()).build())
                .getHasIncome()).isFalse();

        mockMvc.perform(patch("/api/v1/groups/{g}", groupId).header(USER_HEADER, leader)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"hasIncome\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.hasIncome").value(true));
        // По умолчанию доходы есть
        UUID regular = createGroup(leader, "Семья");
        mockMvc.perform(get("/api/v1/groups/{g}", regular).header(USER_HEADER, leader))
                .andExpect(jsonPath("$.hasIncome").value(true));
    }

    @Test
    @DisplayName("Общий бюджет на месяц: лидер и родитель ставят, ребёнку 403, 0 — убрать")
    void monthlyBudget() throws Exception {
        UUID groupId = familyGroup();
        mockMvc.perform(put("/api/v1/groups/{g}/monthly-budget", groupId).header(USER_HEADER, parent)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":1500}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.monthlyBudget").value(1500));
        mockMvc.perform(put("/api/v1/groups/{g}/monthly-budget", groupId).header(USER_HEADER, child)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":100}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/groups/{g}/monthly-budget", groupId).header(USER_HEADER, leader)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":-5}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/v1/groups/{g}/monthly-budget", groupId).header(USER_HEADER, leader)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":0}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.monthlyBudget").doesNotExist());
    }

    // ----------------------------------------------------------------- архив

    @Test
    @DisplayName("Архив: только лидер, без кода приглашения и изменений, не занимает место в лимите")
    void archive() throws Exception {
        UUID groupId = familyGroup();
        String code = inviteCode(groupId, leader);
        mockMvc.perform(post("/api/v1/groups/{g}/archive", groupId).header(USER_HEADER, parent))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/groups/{g}/archive", groupId).header(USER_HEADER, leader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.archived").value(true))
                .andExpect(jsonPath("$.inviteCode").doesNotExist());

        join(UUID.randomUUID(), code).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("GROUP_ARCHIVED"));
        mockMvc.perform(put("/api/v1/groups/{g}/budgets", groupId).header(USER_HEADER, leader)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"food\":100}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("GROUP_ARCHIVED"));
        assertThat(grpc().getGroupInfo(GetGroupInfoRequest.newBuilder().setGroupId(groupId.toString()).build())
                .getArchived()).isTrue();

        // Пока группа в архиве, у лидера освободилось место: 5 новых групп создаются
        for (int i = 1; i <= 5; i++) {
            createGroup(leader, "Группа " + i);
        }
        // Вернуть из архива нельзя — лимит уже занят
        mockMvc.perform(post("/api/v1/groups/{g}/unarchive", groupId).header(USER_HEADER, leader))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("GROUP_LIMIT_REACHED"));
    }

    @Test
    @DisplayName("Возврат из архива снова открывает группу для изменений")
    void unarchive() throws Exception {
        UUID groupId = familyGroup();
        mockMvc.perform(post("/api/v1/groups/{g}/archive", groupId).header(USER_HEADER, leader))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/groups/{g}/unarchive", groupId).header(USER_HEADER, leader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.archived").value(false))
                .andExpect(jsonPath("$.inviteCode").isNotEmpty());
    }

    // ------------------------------------------------------ цели накоплений

    @Test
    @DisplayName("Цели: создание, пополнение, снятие, изменение и удаление; ребёнок только смотрит")
    void goals() throws Exception {
        UUID groupId = familyGroup();
        String body = mockMvc.perform(post("/api/v1/groups/{g}/goals", groupId).header(USER_HEADER, parent)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Отпуск\",\"icon\":\"🏖️\",\"targetAmount\":3000,\"deadline\":\"2027-06-01\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.savedAmount").value(0))
                .andExpect(jsonPath("$.deadline").value("2027-06-01"))
                .andReturn().getResponse().getContentAsString();
        UUID goalId = UUID.fromString(JsonPath.read(body, "$.id"));

        mockMvc.perform(post("/api/v1/groups/{g}/goals", groupId).header(USER_HEADER, child)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Велик\",\"targetAmount\":500}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/groups/{g}/goals", groupId).header(USER_HEADER, leader)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"\",\"targetAmount\":0}"))
                .andExpect(status().isBadRequest());

        deposit(groupId, goalId, "500").andExpect(status().isOk()).andExpect(jsonPath("$.savedAmount").value(500));
        deposit(groupId, goalId, "-200").andExpect(status().isOk()).andExpect(jsonPath("$.savedAmount").value(300));
        deposit(groupId, goalId, "-1000").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("NOT_ENOUGH_SAVED"));

        mockMvc.perform(patch("/api/v1/groups/{g}/goals/{id}", groupId, goalId).header(USER_HEADER, leader)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"targetAmount\":2500,\"clearDeadline\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targetAmount").value(2500))
                .andExpect(jsonPath("$.deadline").doesNotExist());

        // Ребёнок видит цели в группе
        mockMvc.perform(get("/api/v1/groups/{g}", groupId).header(USER_HEADER, child))
                .andExpect(jsonPath("$.goals", hasSize(1)))
                .andExpect(jsonPath("$.goals[0].title").value("Отпуск"));

        mockMvc.perform(delete("/api/v1/groups/{g}/goals/{id}", groupId, goalId).header(USER_HEADER, leader))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/groups/{g}/goals", groupId).header(USER_HEADER, child))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        // Цель из другой группы не найти
        mockMvc.perform(delete("/api/v1/groups/{g}/goals/{id}", groupId, UUID.randomUUID()).header(USER_HEADER, leader))
                .andExpect(status().isNotFound());
    }

    private org.springframework.test.web.servlet.ResultActions deposit(UUID groupId, UUID goalId, String amount)
            throws Exception {
        return mockMvc.perform(post("/api/v1/groups/{g}/goals/{id}/deposit", groupId, goalId).header(USER_HEADER, leader)
                .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":%s}".formatted(amount)));
    }
}

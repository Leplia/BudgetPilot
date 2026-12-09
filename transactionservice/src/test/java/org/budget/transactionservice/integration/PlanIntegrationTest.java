package org.budget.transactionservice.integration;

import com.jayway.jsonpath.JsonPath;
import org.budget.transactionservice.client.GroupSettings;
import org.budget.transactionservice.client.TestGroupClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Планирование доходов и расходов, группы без доходов и архивные группы. */
class PlanIntegrationTest extends AbstractTxIntegrationTest {

    @Autowired
    private TestGroupClient groupClient;

    @AfterEach
    void resetGroups() {
        groupClient.clearInfos();
    }

    private ResultActions createPlanRaw(UUID group, String json) throws Exception {
        return mockMvc.perform(post("/api/v1/groups/{g}/plans", group).header(USER_HEADER, parent)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private UUID createPlan(String json) throws Exception {
        String body = createPlanRaw(groupId, json).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(JsonPath.read(body, "$.id"));
    }

    @Test
    @DisplayName("Создание плана: разовый по умолчанию, тип и повтор в нижнем регистре; валидация")
    void create() throws Exception {
        createPlanRaw(groupId, """
                {"title":"Подарок","type":"expense","amount":150,"categoryId":"other","date":"2027-03-08"}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.repeat").value("none"))
                .andExpect(jsonPath("$.type").value("expense"))
                .andExpect(jsonPath("$.nextDate").value("2027-03-08"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.authorId").value(parent.toString()));

        createPlanRaw(groupId, "{\"title\":\"\",\"type\":\"expense\",\"amount\":0,\"categoryId\":\"food\"}")
                .andExpect(status().isBadRequest());
        createPlanRaw(groupId, """
                {"title":"Зарплата","type":"income","amount":100,"categoryId":"food","date":"2027-01-05"}
                """)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("CATEGORY_TYPE_MISMATCH"));
    }

    @Test
    @DisplayName("Ежемесячный план 31-го: в коротком месяце — последний день, потом снова 31-е")
    void monthly_skipKeepsAnchorDay() throws Exception {
        UUID planId = createPlan("""
                {"title":"Аренда","type":"expense","amount":500,"categoryId":"home","date":"2027-01-31","repeat":"monthly"}
                """);
        skip(planId).andExpect(status().isOk()).andExpect(jsonPath("$.nextDate").value("2027-02-28"));
        skip(planId).andExpect(status().isOk()).andExpect(jsonPath("$.nextDate").value("2027-03-31"));
    }

    @Test
    @DisplayName("Выполнено: создаётся операция по плану, регулярный план сдвигается, разовый закрывается")
    void complete() throws Exception {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        UUID weekly = createPlan("""
                {"title":"Продукты","type":"expense","amount":140,"categoryId":"food","date":"%s","repeat":"weekly"}
                """.formatted(today));
        mockMvc.perform(post("/api/v1/plans/{id}/complete", weekly).header(USER_HEADER, parent)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":152.30}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.transaction.amount").value(152.3))
                .andExpect(jsonPath("$.transaction.description").value("Продукты"))
                .andExpect(jsonPath("$.transaction.categoryId").value("food"))
                .andExpect(jsonPath("$.plan.nextDate").value(today.plusWeeks(1).toString()));

        UUID once = createPlan("""
                {"title":"Подарок","type":"expense","amount":150,"categoryId":"other","date":"%s"}
                """.formatted(today));
        mockMvc.perform(post("/api/v1/plans/{id}/complete", once).header(USER_HEADER, parent))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.transaction.amount").value(150))
                .andExpect(jsonPath("$.plan").doesNotExist());

        mockMvc.perform(get("/api/v1/groups/{g}/plans", groupId).header(USER_HEADER, child))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(get("/api/v1/groups/{g}/transactions", groupId).header(USER_HEADER, parent))
                .andExpect(jsonPath("$.total").value(2));
        // Планы всех моих групп
        mockMvc.perform(get("/api/v1/plans").header(USER_HEADER, parent))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    @DisplayName("Изменение, пауза и удаление плана; пропуск разового плана удаляет его")
    void updateAndDelete() throws Exception {
        UUID planId = createPlan("""
                {"title":"Интернет","type":"expense","amount":45,"categoryId":"home","date":"2027-01-03","repeat":"monthly"}
                """);
        mockMvc.perform(patch("/api/v1/plans/{id}", planId).header(USER_HEADER, parent)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":50,\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(50))
                .andExpect(jsonPath("$.active").value(false));
        mockMvc.perform(patch("/api/v1/plans/{id}", planId).header(USER_HEADER, parent)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"categoryId\":\"salary\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(delete("/api/v1/plans/{id}", planId).header(USER_HEADER, parent))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/plans/{id}", planId).header(USER_HEADER, parent))
                .andExpect(status().isNotFound());

        UUID once = createPlan("""
                {"title":"Подарок","type":"expense","amount":150,"categoryId":"other","date":"2027-03-08"}
                """);
        skip(once).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/groups/{g}/plans", groupId).header(USER_HEADER, parent))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    @DisplayName("Группа без доходов: доход и план дохода → 400 INCOME_DISABLED, расход можно")
    void incomeDisabled() throws Exception {
        groupClient.setInfo(groupId, new GroupSettings("BYN", false, false, false));
        createTxRaw(groupId, parent, "{\"type\":\"income\",\"amount\":100,\"categoryId\":\"salary\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("INCOME_DISABLED"));
        createPlanRaw(groupId, """
                {"title":"Зарплата","type":"income","amount":100,"categoryId":"salary","date":"2027-01-05"}
                """)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("INCOME_DISABLED"));
        createTxRaw(groupId, parent, "{\"type\":\"expense\",\"amount\":100,\"categoryId\":\"food\"}")
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("Архивная группа: операции, планы и запросы → 409 GROUP_ARCHIVED, чтение работает")
    void archived() throws Exception {
        UUID txId = createTx(groupId, parent, "expense", "20", "food", "Хлеб", null);
        UUID planId = createPlan("""
                {"title":"Интернет","type":"expense","amount":45,"categoryId":"home","date":"2027-01-03","repeat":"monthly"}
                """);
        groupClient.setInfo(groupId, new GroupSettings("BYN", true, true, false));

        createTxRaw(groupId, parent, "{\"type\":\"expense\",\"amount\":10,\"categoryId\":\"food\"}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("GROUP_ARCHIVED"));
        mockMvc.perform(delete("/api/v1/transactions/{id}", txId).header(USER_HEADER, parent))
                .andExpect(status().isConflict());
        skip(planId).andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("GROUP_ARCHIVED"));
        createRequestRaw(groupId, child, "{\"title\":\"Мяч\",\"amount\":20,\"categoryId\":\"fun\"}")
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/v1/groups/{g}/transactions", groupId).header(USER_HEADER, parent))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1));
        mockMvc.perform(get("/api/v1/groups/{g}/plans", groupId).header(USER_HEADER, parent))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
    }

    private ResultActions skip(UUID planId) throws Exception {
        return mockMvc.perform(post("/api/v1/plans/{id}/skip", planId).header(USER_HEADER, parent));
    }
}

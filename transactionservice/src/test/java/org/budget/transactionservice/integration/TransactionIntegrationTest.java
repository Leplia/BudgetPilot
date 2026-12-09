package org.budget.transactionservice.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TransactionIntegrationTest extends AbstractTxIntegrationTest {

    @Test
    @DisplayName("GET /categories: 14 категорий из справочника, тип в нижнем регистре")
    void categories() throws Exception {
        mockMvc.perform(get("/api/v1/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(14)))
                .andExpect(jsonPath("$[0].id").value("salary"))
                .andExpect(jsonPath("$[0].type").value("income"))
                .andExpect(jsonPath("$[?(@.id == 'food')].type", contains("expense")));
    }

    @Test
    @DisplayName("POST /transactions: операция создаётся, автор берётся из X-User-Id")
    void create() throws Exception {
        createTxRaw(groupId, parent, """
                {"type":"expense","amount":250.50,"categoryId":"food","description":"Продукты"}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.groupId").value(groupId.toString()))
                .andExpect(jsonPath("$.authorId").value(parent.toString()))
                .andExpect(jsonPath("$.type").value("expense"))
                .andExpect(jsonPath("$.amount").value(250.5))
                .andExpect(jsonPath("$.categoryId").value("food"))
                .andExpect(jsonPath("$.date").isNotEmpty())
                .andExpect(jsonPath("$.requestId").value(nullValue()));
    }

    @Test
    @DisplayName("POST /transactions: сумма ≤ 0, чужой тип категории, будущая дата, нет X-User-Id → ошибки")
    void create_validation() throws Exception {
        createTxRaw(groupId, parent, "{\"type\":\"expense\",\"amount\":0,\"categoryId\":\"food\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
        createTxRaw(groupId, parent, "{\"type\":\"expense\",\"amount\":10,\"categoryId\":\"salary\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("CATEGORY_TYPE_MISMATCH"));
        createTxRaw(groupId, parent, "{\"type\":\"expense\",\"amount\":10,\"categoryId\":\"nope\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("CATEGORY_NOT_FOUND"));
        String future = Instant.now().plus(2, ChronoUnit.DAYS).toString();
        createTxRaw(groupId, parent, "{\"type\":\"expense\",\"amount\":10,\"categoryId\":\"food\",\"date\":\"%s\"}"
                .formatted(future))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("DATE_IN_FUTURE"));
        createTxRaw(groupId, parent, "{\"amount\":10,\"categoryId\":\"food\"}")
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/groups/{g}/transactions", groupId)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /transactions: фильтры по типу, категории, поиску и датам, новые сверху, пагинация")
    void list_filtersAndPaging() throws Exception {
        Instant old = monthsAgo();
        createTx(groupId, parent, "income", "50000", "salary", "Зарплата за месяц", old);
        createTx(groupId, parent, "expense", "1200", "food", "Магнит, продукты", null);
        createTx(groupId, parent, "expense", "300", "cafe", "Кофе", null);
        createTx(UUID.randomUUID(), parent, "expense", "999", "food", "Чужая группа", null);

        mockMvc.perform(get("/api/v1/groups/{g}/transactions", groupId).header(USER_HEADER, parent))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.items[2].categoryId").value("salary")); // самая старая — последняя

        mockMvc.perform(get("/api/v1/groups/{g}/transactions", groupId).header(USER_HEADER, parent)
                        .param("type", "expense"))
                .andExpect(jsonPath("$.total").value(2));
        mockMvc.perform(get("/api/v1/groups/{g}/transactions", groupId).header(USER_HEADER, parent)
                        .param("categoryId", "cafe"))
                .andExpect(jsonPath("$.items[0].description").value("Кофе"));
        mockMvc.perform(get("/api/v1/groups/{g}/transactions", groupId).header(USER_HEADER, parent)
                        .param("search", "МАГНИТ"))
                .andExpect(jsonPath("$.total").value(1));

        LocalDate oldDay = old.atZone(ZoneOffset.UTC).toLocalDate();
        mockMvc.perform(get("/api/v1/groups/{g}/transactions", groupId).header(USER_HEADER, parent)
                        .param("from", oldDay.toString()).param("to", oldDay.toString()))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].type").value("income"));

        mockMvc.perform(get("/api/v1/groups/{g}/transactions", groupId).header(USER_HEADER, parent)
                        .param("page", "2").param("size", "2"))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.items", hasSize(1)));
    }

    @Test
    @DisplayName("DELETE /transactions/{id}: удаление, повторно — 404")
    void delete_transaction() throws Exception {
        UUID id = createTx(groupId, parent, "expense", "100", "food", "Хлеб", null);
        mockMvc.perform(delete("/api/v1/transactions/{id}", id).header(USER_HEADER, parent))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/transactions/{id}", id).header(USER_HEADER, parent))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("TRANSACTION_NOT_FOUND"));
    }

    @Test
    @DisplayName("GET /transactions/recent: последние операции по всем группам пользователя, не больше limit")
    void recent() throws Exception {
        UUID otherGroup = UUID.randomUUID();
        createTx(groupId, parent, "expense", "100", "food", "Первая", monthsAgo());
        createTx(otherGroup, parent, "expense", "200", "cafe", "Вторая", null);
        createTx(groupId, parent, "income", "300", "salary", "Третья", null);

        mockMvc.perform(get("/api/v1/transactions/recent").header(USER_HEADER, parent).param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].description", not(hasItem("Первая"))));
        mockMvc.perform(get("/api/v1/transactions/recent").header(USER_HEADER, UUID.randomUUID()))
                .andExpect(jsonPath("$", hasSize(0)));
    }
}

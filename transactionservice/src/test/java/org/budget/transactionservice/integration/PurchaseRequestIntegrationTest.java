package org.budget.transactionservice.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PurchaseRequestIntegrationTest extends AbstractTxIntegrationTest {

    @Test
    @DisplayName("POST /requests: запрос создаётся в статусе pending, приоритет по умолчанию medium")
    void create() throws Exception {
        createRequestRaw(groupId, child, "{\"title\":\"Билет на концерт\",\"amount\":3500,\"categoryId\":\"fun\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("pending"))
                .andExpect(jsonPath("$.priority").value("medium"))
                .andExpect(jsonPath("$.authorId").value(child.toString()))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
    }

    @Test
    @DisplayName("POST /requests: категория дохода, кривая ссылка, пустое название → 400")
    void create_validation() throws Exception {
        createRequestRaw(groupId, child, "{\"title\":\"X\",\"amount\":10,\"categoryId\":\"salary\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("CATEGORY_TYPE_MISMATCH"));
        createRequestRaw(groupId, child, "{\"title\":\"X\",\"amount\":10,\"categoryId\":\"fun\",\"link\":\"ftp://x\"}")
                .andExpect(status().isBadRequest());
        createRequestRaw(groupId, child, "{\"title\":\" \",\"amount\":10,\"categoryId\":\"fun\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("approve: статус approved и расход с requestId в одной транзакции; повторно — 409")
    void approve_createsExpense() throws Exception {
        UUID requestId = createRequest("Наушники", "4990");

        mockMvc.perform(post("/api/v1/requests/{id}/approve", requestId).header(USER_HEADER, parent)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"comment\":\"Ок, заслужил\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("approved"))
                .andExpect(jsonPath("$.reviewedBy").value(parent.toString()))
                .andExpect(jsonPath("$.reviewComment").value("Ок, заслужил"))
                .andExpect(jsonPath("$.reviewedAt").isNotEmpty());

        mockMvc.perform(get("/api/v1/groups/{g}/transactions", groupId).header(USER_HEADER, parent))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].requestId").value(requestId.toString()))
                .andExpect(jsonPath("$.items[0].type").value("expense"))
                .andExpect(jsonPath("$.items[0].amount").value(4990))
                .andExpect(jsonPath("$.items[0].authorId").value(parent.toString()))
                .andExpect(jsonPath("$.items[0].description").value("Наушники"));

        mockMvc.perform(post("/api/v1/requests/{id}/approve", requestId).header(USER_HEADER, parent))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("REQUEST_ALREADY_REVIEWED"));
    }

    @Test
    @DisplayName("Свой запрос рассматривать нельзя (403), несуществующий — 404")
    void approve_rules() throws Exception {
        UUID requestId = createRequest("Скейт", "6000");
        mockMvc.perform(post("/api/v1/requests/{id}/approve", requestId).header(USER_HEADER, child))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/requests/{id}/approve", UUID.randomUUID()).header(USER_HEADER, parent))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("reject: статус rejected, расход не создаётся")
    void reject() throws Exception {
        UUID requestId = createRequest("Приставка", "45000");
        mockMvc.perform(post("/api/v1/requests/{id}/reject", requestId).header(USER_HEADER, parent)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"comment\":\"Слишком дорого\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("rejected"))
                .andExpect(jsonPath("$.reviewComment").value("Слишком дорого"));
        mockMvc.perform(get("/api/v1/groups/{g}/transactions", groupId).header(USER_HEADER, parent))
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    @DisplayName("DELETE /requests/{id}: отменить может только автор и только pending")
    void cancel() throws Exception {
        UUID pending = createRequest("Книга", "800");
        mockMvc.perform(delete("/api/v1/requests/{id}", pending).header(USER_HEADER, parent))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/requests/{id}", pending).header(USER_HEADER, child))
                .andExpect(status().isNoContent());

        UUID approved = createRequest("Мяч", "1500");
        mockMvc.perform(post("/api/v1/requests/{id}/approve", approved).header(USER_HEADER, parent))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/v1/requests/{id}", approved).header(USER_HEADER, child))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Списки: по группе и по всем группам, фильтр по статусу")
    void lists() throws Exception {
        UUID first = createRequest("Первый", "100");
        createRequest("Второй", "200");
        mockMvc.perform(post("/api/v1/requests/{id}/approve", first).header(USER_HEADER, parent))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/groups/{g}/requests", groupId).header(USER_HEADER, parent))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
        mockMvc.perform(get("/api/v1/groups/{g}/requests", groupId).header(USER_HEADER, parent)
                        .param("status", "pending"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Второй"));
        mockMvc.perform(get("/api/v1/requests").header(USER_HEADER, child).param("status", "approved"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Первый"));
        mockMvc.perform(get("/api/v1/requests").header(USER_HEADER, parent).param("groupId", groupId.toString()))
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    @DisplayName("my-spending: сумма одобренных запросов ребёнка за месяц")
    void mySpending() throws Exception {
        UUID a = createRequest("Кино", "700");
        UUID b = createRequest("Пицца", "1300.50");
        UUID c = createRequest("Игра", "5000");
        mockMvc.perform(post("/api/v1/requests/{id}/approve", a).header(USER_HEADER, parent)).andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/requests/{id}/approve", b).header(USER_HEADER, parent)).andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/requests/{id}/reject", c).header(USER_HEADER, parent)).andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/groups/{g}/requests/my-spending", groupId).header(USER_HEADER, child))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value(currentMonth()))
                .andExpect(jsonPath("$.spent").value(2000.5));
    }
}

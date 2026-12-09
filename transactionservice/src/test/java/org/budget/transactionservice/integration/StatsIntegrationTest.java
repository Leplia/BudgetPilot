package org.budget.transactionservice.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StatsIntegrationTest extends AbstractTxIntegrationTest {

    /** Прошлый месяц: доход 50000. Текущий: доход 10000, расходы 1200 (food, parent) + 300 (cafe, child). */
    private void seed() throws Exception {
        createTx(groupId, parent, "income", "50000", "salary", "Зарплата", monthsAgo());
        createTx(groupId, parent, "income", "10000", "freelance", "Подработка", null);
        createTx(groupId, parent, "expense", "1200", "food", "Продукты", null);
        createTx(groupId, child, "expense", "300", "cafe", "Кофе", null);
    }

    @Test
    @DisplayName("summary: баланс за всё время, доходы и расходы — только за месяц")
    void summary() throws Exception {
        seed();
        mockMvc.perform(get("/api/v1/groups/{g}/stats/summary", groupId).header(USER_HEADER, parent))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value(currentMonth()))
                .andExpect(jsonPath("$.balance").value(58500))
                .andExpect(jsonPath("$.income").value(10000))
                .andExpect(jsonPath("$.expense").value(1500));
    }

    @Test
    @DisplayName("summary: пустая группа даёт нули, неверный месяц → 400")
    void summary_emptyAndInvalidMonth() throws Exception {
        mockMvc.perform(get("/api/v1/groups/{g}/stats/summary", UUID.randomUUID()).header(USER_HEADER, parent))
                .andExpect(jsonPath("$.balance").value(0))
                .andExpect(jsonPath("$.expense").value(0));
        mockMvc.perform(get("/api/v1/groups/{g}/stats/summary", groupId).header(USER_HEADER, parent)
                        .param("month", "2026-13"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("by-category и by-author: расходы за месяц по категориям и по авторам")
    void byCategoryAndAuthor() throws Exception {
        seed();
        mockMvc.perform(get("/api/v1/groups/{g}/stats/by-category", groupId).header(USER_HEADER, parent))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.food").value(1200))
                .andExpect(jsonPath("$.cafe").value(300))
                .andExpect(jsonPath("$.salary").doesNotExist());
        mockMvc.perform(get("/api/v1/groups/{g}/stats/by-author", groupId).header(USER_HEADER, parent))
                .andExpect(jsonPath("$['%s']".formatted(parent)).value(1200))
                .andExpect(jsonPath("$['%s']".formatted(child)).value(300));
    }

    @Test
    @DisplayName("monthly: ровно N месяцев по порядку, включая пустые; текущий месяц — последний")
    void monthly() throws Exception {
        seed();
        mockMvc.perform(get("/api/v1/groups/{g}/stats/monthly", groupId).header(USER_HEADER, parent)
                        .param("months", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[2].month").value(currentMonth()))
                .andExpect(jsonPath("$[2].income").value(10000))
                .andExpect(jsonPath("$[2].expense").value(1500))
                .andExpect(jsonPath("$[*].income", hasItem(50000.0))); // суммы из БД приходят как 50000.00
    }

    @Test
    @DisplayName("overview: сводка по всем группам пользователя")
    void overview() throws Exception {
        seed();
        UUID secondGroup = UUID.randomUUID();
        createTx(secondGroup, parent, "expense", "700", "home", "Коммуналка", null);

        mockMvc.perform(get("/api/v1/stats/overview").header(USER_HEADER, parent))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[?(@.groupId == '%s')].balance".formatted(groupId), contains(58500.0)))
                .andExpect(jsonPath("$[?(@.groupId == '%s')].expense".formatted(secondGroup), contains(700.0)));
    }
}

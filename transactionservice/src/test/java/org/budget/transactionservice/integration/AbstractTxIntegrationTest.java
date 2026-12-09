package org.budget.transactionservice.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Полный Spring-контекст, реальный Postgres (профиль "test"), HTTP через MockMvc.
 * Каждый тест в транзакции с откатом. Пользователь — заголовок X-User-Id, как от gateway.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
abstract class AbstractTxIntegrationTest {
    protected static final String USER_HEADER = "X-User-Id";

    protected final UUID groupId = UUID.randomUUID();
    protected final UUID parent = UUID.randomUUID();
    protected final UUID child = UUID.randomUUID();

    @Autowired
    private WebApplicationContext context;

    protected MockMvc mockMvc;

    @BeforeEach
    void setUpMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    protected ResultActions createTxRaw(UUID group, UUID user, String json) throws Exception {
        return mockMvc.perform(post("/api/v1/groups/{g}/transactions", group).header(USER_HEADER, user)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /** Создаёт операцию и возвращает её id. date = null — текущий момент. */
    protected UUID createTx(UUID group, UUID user, String type, String amount, String categoryId,
                            String description, Instant date) throws Exception {
        String json = """
                {"type":"%s","amount":%s,"categoryId":"%s","description":"%s"%s}
                """.formatted(type, amount, categoryId, description,
                date == null ? "" : ",\"date\":\"" + date + "\"");
        String body = createTxRaw(group, user, json).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(JsonPath.read(body, "$.id"));
    }

    protected ResultActions createRequestRaw(UUID group, UUID user, String json) throws Exception {
        return mockMvc.perform(post("/api/v1/groups/{g}/requests", group).header(USER_HEADER, user)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /** Ребёнок создаёт запрос на покупку; возвращает его id. */
    protected UUID createRequest(String title, String amount) throws Exception {
        String body = createRequestRaw(groupId, child, """
                {"title":"%s","amount":%s,"categoryId":"fun","comment":"Очень хочу","priority":"high"}
                """.formatted(title, amount))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return UUID.fromString(JsonPath.read(body, "$.id"));
    }

    protected static String currentMonth() {
        return YearMonth.now(ZoneOffset.UTC).toString();
    }

    /** Момент, который точно относится к одному из прошлых месяцев. */
    protected static Instant monthsAgo() {
        return YearMonth.now(ZoneOffset.UTC).atDay(1).atStartOfDay().toInstant(ZoneOffset.UTC)
                .minusSeconds(40L * 24 * 3600);
    }
}

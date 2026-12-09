package org.budget.authservice.integration;

import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.budget.authservice.repository.AuthRepository;
import org.budget.authservice.repository.UserRepository;
import org.budget.authservice.session.InMemorySessionStore;
import org.budget.authservice.util.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Общая основа интеграционных тестов: полный Spring-контекст, реальный Postgres (профиль "test"),
 * реальная цепочка Spring Security, HTTP-слой эмулируется через MockMvc.
 *
 * Каждый тест выполняется в транзакции, которая откатывается в конце, поэтому база остаётся чистой.
 * MockMvc работает в том же потоке, так что сервисы участвуют в этой же транзакции.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
abstract class AbstractIntegrationTest {

    protected static final String LOGIN = "john";
    protected static final String EMAIL = "john@test.local";
    protected static final String PASSWORD = "Passw0rd!";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    protected AuthRepository authRepository;
    @Autowired
    protected UserRepository userRepository;
    @Autowired
    protected PasswordEncoder passwordEncoder;
    @Autowired
    protected JwtTokenProvider jwtTokenProvider;
    @Autowired
    protected InMemorySessionStore sessions;
    @PersistenceContext
    protected EntityManager entityManager;

    protected MockMvc mockMvc;

    protected record Tokens(String access, String refresh) {
    }

    @BeforeEach
    void setUpMockMvc() {
        sessions.clear();
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    /** Отправляет накопленные изменения в БД и очищает кэш Hibernate: дальше данные читаются из базы. */
    protected void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    /** Регистрирует пользователя через API и возвращает выданные токены. */
    protected Tokens register(String login, String email, boolean rememberMe) throws Exception {
        String body = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"login":"%s","email":"%s","password":"%s","country":"NL",
                                 "firstName":"John","lastName":"Doe","photoUrl":null,"rememberMe":%b}
                                """.formatted(login, email, PASSWORD, rememberMe)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String access = JsonPath.read(body, "$.accessToken");
        String refresh = JsonPath.read(body, "$.refreshToken");
        return new Tokens(access, refresh);
    }

    protected Tokens registerDefault(boolean rememberMe) throws Exception {
        return register(LOGIN, EMAIL, rememberMe);
    }

    protected ResultActions login(String identifier, String password, boolean rememberMe) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"login":"%s","password":"%s","rememberMe":%b}
                        """.formatted(identifier, password, rememberMe)));
    }

    protected ResultActions refresh(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(refreshToken == null ? "{}" : "{\"refreshToken\":\"%s\"}".formatted(refreshToken)));
    }

    protected Tokens tokensFrom(ResultActions result) throws Exception {
        String body = result.andReturn().getResponse().getContentAsString();
        String access = JsonPath.read(body, "$.accessToken");
        String refresh = JsonPath.read(body, "$.refreshToken");
        return new Tokens(access, refresh);
    }

    /** id сессии из access- или refresh-токена. */
    protected String sessionOf(String token) {
        return jwtTokenProvider.extractSessionId(jwtTokenProvider.verify(token).getPayload());
    }

    protected UUID credentialId() {
        return authRepository.findByLogin(LOGIN).orElseThrow().getId();
    }

    protected UUID userId() {
        return authRepository.findByLogin(LOGIN).orElseThrow().getUser().getId();
    }
}

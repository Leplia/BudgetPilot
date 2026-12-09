package org.budget.authservice.integration;

import org.budget.authservice.model.AccountRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** ЛР5: проверка токена с учётом сессии в Redis, роли, операции администратора. */
class SessionIntegrationTest extends AbstractIntegrationTest {

    private ResultActions validate(String token) throws Exception {
        return mockMvc.perform(post("/internal/sessions/validate")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"%s\"}".formatted(token)));
    }

    @Test
    @DisplayName("validate: валидный JWT с активной сессией -> пользователь, сессия и роль")
    void validate_activeSession() throws Exception {
        Tokens tokens = registerDefault(false);
        flushAndClear();

        validate(tokens.access())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(credentialId().toString()))
                .andExpect(jsonPath("$.sessionId").value(sessionOf(tokens.access())))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.login").value(LOGIN));
    }

    @Test
    @DisplayName("validate: валидный JWT, но сессия истекла по TTL -> 401 SESSION_EXPIRED")
    void validate_expiredSession() throws Exception {
        Tokens tokens = registerDefault(false);
        sessions.expire(sessionOf(tokens.access()));

        validate(tokens.access())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("SESSION_EXPIRED"));
    }

    @Test
    @DisplayName("validate: после logout тот же JWT больше не принимается")
    void validate_afterLogout() throws Exception {
        Tokens tokens = registerDefault(false);
        flushAndClear();
        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("X-User-Id", credentialId())
                        .header("X-Session-Id", sessionOf(tokens.access())))
                .andExpect(status().isNoContent());

        validate(tokens.access()).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("SESSION_EXPIRED"));
    }

    @Test
    @DisplayName("validate: подделанный токен и refresh вместо access -> 401 TOKEN_INVALID")
    void validate_invalidToken() throws Exception {
        Tokens tokens = registerDefault(true);

        validate(tokens.access() + "x").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("TOKEN_INVALID"));
        validate(tokens.refresh()).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("TOKEN_INVALID"));
    }

    @Test
    @DisplayName("GET /users/me/sessions: каждое устройство — отдельная сессия, текущая отмечена")
    void mySessions() throws Exception {
        Tokens first = registerDefault(false);
        flushAndClear();
        login(LOGIN, PASSWORD, false).andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/users/me/sessions")
                        .header("X-User-Id", credentialId())
                        .header("X-Session-Id", sessionOf(first.access())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].current").value(true))
                .andExpect(jsonPath("$[1].current").value(false));
    }

    @Test
    @DisplayName("admin: без роли ADMIN -> 403; администратор завершает сессии и меняет роль")
    void adminOperations() throws Exception {
        Tokens tokens = registerDefault(false);
        flushAndClear();
        UUID id = credentialId();
        String url = "/api/v1/admin/users/" + id + "/sessions";

        mockMvc.perform(delete(url).header("X-User-Role", "USER"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
        assertThat(sessions.listForUser(id)).hasSize(1);

        mockMvc.perform(get("/api/v1/admin/users").header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].activeSessions").value(1));
        mockMvc.perform(delete(url).header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.terminated").value(1));
        validate(tokens.access()).andExpect(status().isUnauthorized());

        mockMvc.perform(patch("/api/v1/admin/users/" + id + "/role").header("X-User-Role", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));
        flushAndClear();
        assertThat(authRepository.findById(id).orElseThrow().getRole()).isEqualTo(AccountRole.ADMIN);

        Tokens admin = tokensFrom(login(LOGIN, PASSWORD, false).andExpect(status().isOk()));
        validate(admin.access()).andExpect(jsonPath("$.role").value("ADMIN"));
    }
}

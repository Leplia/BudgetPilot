package org.budget.authservice.integration;

import org.budget.authservice.model.Credential;
import org.budget.authservice.notification.AccountNotifier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Новые эндпоинты аккаунта: профиль, смена email и пароля, ссылки из писем, выход, внутренние. */
class AccountIntegrationTest extends AbstractIntegrationTest {
    private static final String USER_HEADER = "X-User-Id";

    @MockitoBean
    private AccountNotifier notifier;

    /** Последняя ссылка подтверждения email из «письма». */
    private String lastVerifyToken() {
        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(notifier, atLeastOnce()).sendEmailVerification(anyString(), link.capture());
        return tokenFrom(link.getValue());
    }

    private String lastResetToken() {
        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(notifier, atLeastOnce()).sendPasswordReset(anyString(), link.capture());
        return tokenFrom(link.getValue());
    }

    private static String tokenFrom(String link) {
        return link.substring(link.indexOf("token=") + "token=".length());
    }

    private void postJson(String url, UUID userId, String json, int expectedStatus) throws Exception {
        var request = post(url).contentType(MediaType.APPLICATION_JSON).content(json);
        if (userId != null) {
            request.header(USER_HEADER, userId);
        }
        mockMvc.perform(request).andExpect(status().is(expectedStatus));
    }

    // -------------------------------------------------------------- регистрация

    @Test
    @DisplayName("register: валюта по стране, цвет аватара, письмо с подтверждением, email не подтверждён")
    void register_setsDefaultsAndSendsVerification() throws Exception {
        registerDefault(false);
        flushAndClear();

        verify(notifier).sendEmailVerification(eq(EMAIL), contains("/verify-email?token="));
        mockMvc.perform(get("/api/v1/users/me").header(USER_HEADER, credentialId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(credentialId().toString()))
                .andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.baseCurrency").value("EUR")) // страна NL
                .andExpect(jsonPath("$.avatarColor", matchesPattern("#[0-9a-f]{6}")))
                .andExpect(jsonPath("$.emailVerified").value(false))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
    }

    @Test
    @DisplayName("register: занятый логин → 409 (1402), занятый email в другом регистре → 409 (1401)")
    void register_uniqueness() throws Exception {
        registerDefault(false);
        flushAndClear();
        postJson("/api/v1/auth/register", null, """
                {"login":"%s","email":"other@test.local","password":"Passw0rd!","country":"RU",
                 "firstName":"A","lastName":"B","rememberMe":false}""".formatted(LOGIN), 409);
        postJson("/api/v1/auth/register", null, """
                {"login":"other","email":"%s","password":"Passw0rd!","country":"RU",
                 "firstName":"A","lastName":"B","rememberMe":false}""".formatted(EMAIL.toUpperCase()), 409);
    }

    @Test
    @DisplayName("verify-email: токен подтверждает email, повторно → 400 INVALID_TOKEN")
    void verifyEmail() throws Exception {
        registerDefault(false);
        String token = lastVerifyToken();

        postJson("/api/v1/auth/verify-email", null, "{\"token\":\"%s\"}".formatted(token), 204);
        flushAndClear();
        assertThat(authRepository.findByLogin(LOGIN).orElseThrow().isEmailVerified()).isTrue();

        mockMvc.perform(post("/api/v1/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"%s\"}".formatted(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_TOKEN"));
    }

    // ------------------------------------------------------------------ профиль

    @Test
    @DisplayName("PATCH /users/me: меняются только переданные поля, кривой цвет → 400")
    void updateProfile() throws Exception {
        registerDefault(false);
        flushAndClear();
        UUID id = credentialId();

        mockMvc.perform(patch("/api/v1/users/me").header(USER_HEADER, id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Ольга\",\"baseCurrency\":\"RUB\",\"avatarColor\":\"#16a34a\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Ольга"))
                .andExpect(jsonPath("$.lastName").value("Doe"))
                .andExpect(jsonPath("$.baseCurrency").value("RUB"))
                .andExpect(jsonPath("$.avatarColor").value("#16a34a"));

        mockMvc.perform(patch("/api/v1/users/me").header(USER_HEADER, id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"avatarColor\":\"red\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    // ------------------------------------------------------------------- пароль

    @Test
    @DisplayName("POST /users/me/password: проверки и успешная смена с завершением других сессий")
    void changePassword() throws Exception {
        registerDefault(true);
        flushAndClear();
        UUID id = credentialId();
        String url = "/api/v1/users/me/password";

        mockMvc.perform(post(url).header(USER_HEADER, id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"wrong\",\"newPassword\":\"NewPassw0rd!\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("WRONG_PASSWORD"));
        postJson(url, id, "{\"currentPassword\":\"%s\",\"newPassword\":\"short\"}".formatted(PASSWORD), 400);
        mockMvc.perform(post(url).header(USER_HEADER, id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}".formatted(PASSWORD, PASSWORD)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("SAME_PASSWORD"));

        postJson(url, id, "{\"currentPassword\":\"%s\",\"newPassword\":\"NewPassw0rd!\"}".formatted(PASSWORD), 204);
        flushAndClear();

        assertThat(sessions.listForUser(id)).isEmpty(); // прочие сессии завершены
        login(LOGIN, "NewPassw0rd!", false).andExpect(status().isOk());
        login(LOGIN, PASSWORD, false).andExpect(status().isUnauthorized());
    }

    // -------------------------------------------------------------------- email

    @Test
    @DisplayName("POST /users/me/email: email меняется только после перехода по ссылке")
    void changeEmail() throws Exception {
        registerDefault(false);
        register("jane", "jane@test.local", false);
        flushAndClear();
        UUID id = credentialId();
        String url = "/api/v1/users/me/email";

        postJson(url, id, "{\"newEmail\":\"new@test.local\",\"password\":\"wrong\"}", 400);
        mockMvc.perform(post(url).header(USER_HEADER, id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newEmail\":\"JANE@test.local\",\"password\":\"%s\"}".formatted(PASSWORD)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("EMAIL_TAKEN"));

        postJson(url, id, "{\"newEmail\":\"new@test.local\",\"password\":\"%s\"}".formatted(PASSWORD), 204);
        verify(notifier).sendEmailVerification(eq("new@test.local"), contains("token="));
        flushAndClear();
        assertThat(authRepository.findById(id).orElseThrow().getEmail()).isEqualTo(EMAIL);

        postJson("/api/v1/auth/verify-email", null, "{\"token\":\"%s\"}".formatted(lastVerifyToken()), 204);
        flushAndClear();
        Credential updated = authRepository.findById(id).orElseThrow();
        assertThat(updated.getEmail()).isEqualTo("new@test.local");
        assertThat(updated.isEmailVerified()).isTrue();
        login("new@test.local", PASSWORD, false).andExpect(status().isOk());
    }

    // -------------------------------------------------------- сброс пароля

    @Test
    @DisplayName("forgot-password: всегда 204; reset-password по токену меняет пароль, токен одноразовый")
    void forgotAndResetPassword() throws Exception {
        registerDefault(true);
        flushAndClear();

        postJson("/api/v1/auth/forgot-password", null, "{\"email\":\"nobody@test.local\"}", 204);
        verify(notifier, never()).sendPasswordReset(anyString(), anyString());

        postJson("/api/v1/auth/forgot-password", null, "{\"email\":\"%s\"}".formatted(EMAIL), 204);
        String token = lastResetToken();

        postJson("/api/v1/auth/reset-password", null,
                "{\"token\":\"%s\",\"newPassword\":\"Reset123!\"}".formatted(token), 204);
        flushAndClear();
        assertThat(sessions.listForUser(credentialId())).isEmpty(); // после сброса пароля все сессии завершены
        login(LOGIN, "Reset123!", false).andExpect(status().isOk());

        postJson("/api/v1/auth/reset-password", null,
                "{\"token\":\"%s\",\"newPassword\":\"Another123!\"}".formatted(token), 400);
    }

    // ------------------------------------------------------- выход и удаление

    @Test
    @DisplayName("logout: сессия удалена из Redis, обновить токены больше нельзя")
    void logout() throws Exception {
        Tokens tokens = registerDefault(true);
        flushAndClear();
        UUID id = credentialId();

        String sid = sessionOf(tokens.access());
        mockMvc.perform(post("/api/v1/auth/logout").header(USER_HEADER, id).header("X-Session-Id", sid))
                .andExpect(status().isNoContent());
        assertThat(sessions.find(sid)).isEmpty();
        refresh(tokens.refresh()).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("DELETE /users/me: аккаунт удалён, профиль → 404")
    void deleteMe() throws Exception {
        registerDefault(false);
        flushAndClear();
        UUID id = credentialId();

        mockMvc.perform(delete("/api/v1/users/me").header(USER_HEADER, id)).andExpect(status().isNoContent());
        flushAndClear();
        mockMvc.perform(get("/api/v1/users/me").header(USER_HEADER, id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("USER_NOT_FOUND"));
        assertThat(authRepository.findById(id)).isEmpty();
    }
}

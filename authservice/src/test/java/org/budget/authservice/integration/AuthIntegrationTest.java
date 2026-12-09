package org.budget.authservice.integration;

import com.jayway.jsonpath.JsonPath;
import io.jsonwebtoken.Claims;
import org.budget.authservice.model.Credential;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


class AuthIntegrationTest extends AbstractIntegrationTest {

    // ---------- register ----------

    @Test
    @DisplayName("register с rememberMe: credential и user сохранены, пароль захеширован, создана сессия")
    void register_withRememberMe_persistsEverything() throws Exception {
        Tokens tokens = registerDefault(true);
        flushAndClear();

        Credential credential = authRepository.findByLogin(LOGIN).orElseThrow();
        assertThat(credential.getEmail()).isEqualTo(EMAIL);
        assertThat(credential.getPassword()).isNotEqualTo(PASSWORD);
        assertThat(passwordEncoder.matches(PASSWORD, credential.getPassword())).isTrue();
        assertThat(sessions.find(sessionOf(tokens.access()))).get()
                .satisfies(s -> assertThat(s.userId()).isEqualTo(credential.getId()))
                .satisfies(s -> assertThat(s.refreshHash()).isNotBlank());
        assertThat(credential.getRole().name()).isEqualTo("USER");

        assertThat(credential.getUser()).isNotNull();
        assertThat(credential.getUser().getFirstName()).isEqualTo("John");
        assertThat(credential.getUser().getLastName()).isEqualTo("Doe");
        assertThat(credential.getUser().getCountry()).isEqualTo("NL");

        Claims claims = jwtTokenProvider.verify(tokens.access()).getPayload();
        assertThat(jwtTokenProvider.extractUserId(claims)).isEqualTo(credential.getId());
        assertThat(jwtTokenProvider.extractLogin(claims)).isEqualTo(LOGIN);
        assertThat(jwtTokenProvider.isRefreshToken(claims)).isFalse();
    }

    @Test
    @DisplayName("register без rememberMe: refresh-токена нет ни в ответе, ни в сессии")
    void register_withoutRememberMe_hasNoRefreshToken() throws Exception {
        Tokens tokens = registerDefault(false);
        flushAndClear();

        assertThat(tokens.access()).isNotBlank();
        assertThat(tokens.refresh()).isNull();
        assertThat(sessions.find(sessionOf(tokens.access())).orElseThrow().refreshHash()).isEmpty();
    }

    // ---------- login ----------

    @Test
    @DisplayName("login: работает и по логину, и по email, токен содержит id credential")
    void login_byLoginAndByEmail() throws Exception {
        registerDefault(false);
        flushAndClear();
        UUID credentialId = credentialId();

        for (String identifier : new String[]{LOGIN, EMAIL}) {
            Tokens tokens = tokensFrom(login(identifier, PASSWORD, false)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accessToken").isNotEmpty()));

            Claims claims = jwtTokenProvider.verify(tokens.access()).getPayload();
            assertThat(jwtTokenProvider.extractUserId(claims)).isEqualTo(credentialId);
            assertThat(jwtTokenProvider.extractLogin(claims)).isEqualTo(LOGIN);
        }
    }

    @Test
    @DisplayName("login с rememberMe: в ответе есть refresh-токен нужного типа")
    void login_withRememberMe_returnsRefreshToken() throws Exception {
        registerDefault(false);
        flushAndClear();

        Tokens tokens = tokensFrom(login(LOGIN, PASSWORD, true).andExpect(status().isOk()));

        assertThat(tokens.refresh()).isNotBlank();
        Claims claims = jwtTokenProvider.verify(tokens.refresh()).getPayload();
        assertThat(jwtTokenProvider.isRefreshToken(claims)).isTrue();
    }

    @Test
    @DisplayName("login: неверный пароль -> 401 и код 1403")
    void login_wrongPassword_returnsError1403() throws Exception {
        registerDefault(false);
        flushAndClear();

        login(LOGIN, "definitely-wrong", false)
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(containsString("1403")));
    }

    @Test
    @DisplayName("login: несуществующий пользователь -> 401 и код 1403")
    void login_unknownUser_returnsError1403() throws Exception {
        login("ghost", PASSWORD, false)
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(containsString("1403")));
    }

    // ---------- refresh ----------

    @Test
    @DisplayName("refresh после регистрации с rememberMe: новая пара токенов, ротация в сессии")
    void refresh_afterRegisterWithRememberMe_updatesStoredToken() throws Exception {
        Tokens tokens = registerDefault(true);
        flushAndClear();
        UUID credentialId = credentialId();

        String body = refresh(tokens.refresh())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value(EMAIL))
                .andReturn().getResponse().getContentAsString();
        String newRefresh = JsonPath.read(body, "$.refreshToken");
        String newAccess = JsonPath.read(body, "$.accessToken");
        flushAndClear();

        assertThat(sessionOf(newRefresh)).isEqualTo(sessionOf(tokens.refresh())); // та же сессия, новый токен
        assertThat(newRefresh).isNotEqualTo(tokens.refresh());
        Claims claims = jwtTokenProvider.verify(newAccess).getPayload();
        assertThat(jwtTokenProvider.extractUserId(claims)).isEqualTo(credentialId);

        // Ротация: старый refresh-токен больше не работает
        refresh(tokens.refresh())
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(containsString("1404")));
    }

    @Test
    @DisplayName("refresh после login: токен сохранён в БД и обменивается на новую пару")
    void refresh_afterLogin_works() throws Exception {
        registerDefault(false);
        flushAndClear();
        Tokens tokens = tokensFrom(login(EMAIL, PASSWORD, true).andExpect(status().isOk()));
        flushAndClear();

        refresh(tokens.refresh()).andExpect(status().isOk());
    }

    @Test
    @DisplayName("refresh-токен, не выданный сессии (вход без rememberMe) -> 401 и код 1404")
    void refresh_withoutStoredToken_returnsError1404() throws Exception {
        Tokens tokens = registerDefault(false);
        flushAndClear();
        String forged = jwtTokenProvider.generateRefreshToken(credentialId(), sessionOf(tokens.access()));

        refresh(forged)
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(containsString("1404")));
    }

    @Test
    @DisplayName("refresh: access-токен вместо refresh или мусор -> 401 и код 1404")
    void refresh_wrongToken_returnsError1404() throws Exception {
        Tokens tokens = registerDefault(true);
        flushAndClear();

        refresh(tokens.access()).andExpect(status().isUnauthorized());
        refresh("not-a-jwt")
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(containsString("1404")));
    }

    // ---------- update ----------

    @Test
    @DisplayName("update: после смены email и пароля вход работает только с новыми данными")
    void updateCredentials_changesLoginData() throws Exception {
        registerDefault(false);
        flushAndClear();

        mockMvc.perform(put("/api/v1/auth/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"login":"%s","email":"new@test.local","newPass":"NewPassw0rd!"}
                                """.formatted(LOGIN)))
                .andExpect(status().isNoContent());
        flushAndClear();

        assertThat(authRepository.findByLogin(LOGIN).orElseThrow().getEmail()).isEqualTo("new@test.local");

        login(LOGIN, "NewPassw0rd!", false).andExpect(status().isOk());
        login("new@test.local", "NewPassw0rd!", false).andExpect(status().isOk());
        login(LOGIN, PASSWORD, false)
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(containsString("1403")));
    }

    @Test
    @DisplayName("update: неизвестный login -> 401 и код 1403")
    void updateCredentials_unknownLogin_returnsError1403() throws Exception {
        mockMvc.perform(put("/api/v1/auth/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"login":"ghost","email":"x@test.local","newPass":"NewPassw0rd!"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(containsString("1403")));
    }
}

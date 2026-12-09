package org.budget.authservice.integration;

import org.budget.authservice.model.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Сквозные сценарии /api/v1/users против реального Postgres.
 * Пользователь создаётся через реальный /auth/register, id берётся из БД.
 */
class UserIntegrationTest extends AbstractIntegrationTest {

    @Test
    @DisplayName("Аудит: при регистрации у пользователя заполняются createdAt и updatedAt, createdBy пуст")
    void register_fillsAuditFields() throws Exception {
        registerDefault(false);
        flushAndClear();

        User user = userRepository.findById(userId()).orElseThrow();

        assertThat(user.getCreatedAt()).isNotNull();
        assertThat(user.getUpdatedAt()).isNotNull();
        assertThat(user.getCreatedBy()).isNull(); // регистрация анонимная
    }

    // ---------- GET /users/{id} ----------

    @Test
    @DisplayName("GET /users/{id}: возвращает профиль, созданный при регистрации")
    void getUser_returnsProfile() throws Exception {
        registerDefault(false);
        flushAndClear();

        mockMvc.perform(get("/api/v1/users/{id}", userId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("John"))
                .andExpect(jsonPath("$.lastName").value("Doe"))
                .andExpect(jsonPath("$.country").value("NL"));
    }

    @Test
    @DisplayName("GET /users/{id}: неизвестный id -> 404 и код 1405")
    void getUser_unknownId_returnsError1405() throws Exception {
        mockMvc.perform(get("/api/v1/users/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("1405")));
    }

    @Test
    @DisplayName("GET /users/{id}: id не UUID -> 400")
    void getUser_invalidUuid_returnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/v1/users/{id}", "not-a-uuid"))
                .andExpect(status().isBadRequest());
    }

    // ---------- POST /users/update ----------

    @Test
    @DisplayName("POST /users/update: изменения профиля сохраняются в БД и видны через GET")
    void updateUser_persistsChanges() throws Exception {
        registerDefault(false);
        flushAndClear();
        UUID userId = userId();

        mockMvc.perform(post("/api/v1/users/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"login":"%s","firstName":"Max","lastName":"Payne",
                                 "country":"DE","photoUrl":"http://photo"}
                                """.formatted(LOGIN)))
                .andExpect(status().isNoContent());
        flushAndClear();

        User stored = userRepository.findById(userId).orElseThrow();
        assertThat(stored.getFirstName()).isEqualTo("Max");
        assertThat(stored.getLastName()).isEqualTo("Payne");
        assertThat(stored.getCountry()).isEqualTo("DE");
        assertThat(stored.getPhotoUrl()).isEqualTo("http://photo");

        mockMvc.perform(get("/api/v1/users/{id}", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Max"))
                .andExpect(jsonPath("$.country").value("DE"))
                .andExpect(jsonPath("$.photoUrl").value("http://photo"));
    }

    @Test
    @DisplayName("POST /users/update: неизвестный login -> 401 и код 1403")
    void updateUser_unknownLogin_returnsError1403() throws Exception {
        mockMvc.perform(post("/api/v1/users/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"login":"ghost","firstName":"Max","lastName":"Payne","country":"DE"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(containsString("1403")));
    }

    // ---------- DELETE /users/{id} ----------

    @Test
    @DisplayName("DELETE /users/{id}: удаляет пользователя вместе с credential")
    void deleteUser_removesUserAndCredential() throws Exception {
        registerDefault(false);
        flushAndClear();
        UUID userId = userId();

        mockMvc.perform(delete("/api/v1/users/{id}", userId))
                .andExpect(status().isNoContent());
        flushAndClear();

        assertThat(userRepository.existsById(userId)).isFalse();
        assertThat(authRepository.findByLogin(LOGIN)).isEmpty();
        mockMvc.perform(get("/api/v1/users/{id}", userId))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("1405")));
        login(LOGIN, PASSWORD, false)
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(containsString("1403")));
    }

    @Test
    @DisplayName("DELETE /users/{id}: неизвестный id -> 404 и код 1405")
    void deleteUser_unknownId_returnsError1405() throws Exception {
        mockMvc.perform(delete("/api/v1/users/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("1405")));
    }
}

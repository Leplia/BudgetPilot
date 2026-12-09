package org.budget.authservice.controller;

import org.budget.authservice.dto.UserDto;
import org.budget.authservice.dto.UserUpdateRequest;
import org.budget.authservice.exception.GlobalExceptionHandler;
import org.budget.authservice.exception.UserNotFoundException;
import org.budget.authservice.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


@ExtendWith(MockitoExtension.class)
class UserControllerTest {
    private static final UUID USER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @Mock
    private UserService userService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new UserController(userService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    // ---------- POST /api/v1/users/update ----------

    @Test
    @DisplayName("POST /users/update: 204, данные профиля передаются в сервис")
    void updateUser_returnsNoContent() throws Exception {
        mockMvc.perform(post("/api/v1/users/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"login":"john","firstName":"Max","lastName":"Payne",
                                 "country":"DE","photoUrl":"http://photo"}
                                """))
                .andExpect(status().isNoContent());

        ArgumentCaptor<UserUpdateRequest> captor = ArgumentCaptor.forClass(UserUpdateRequest.class);
        verify(userService).updateUser(captor.capture());
        UserUpdateRequest request = captor.getValue();
        assertThat(request.getLogin()).isEqualTo("john");
        assertThat(request.getFirstName()).isEqualTo("Max");
        assertThat(request.getLastName()).isEqualTo("Payne");
        assertThat(request.getCountry()).isEqualTo("DE");
        assertThat(request.getPhotoUrl()).isEqualTo("http://photo");
    }

    // ---------- GET /api/v1/users/{id} ----------

    @Test
    @DisplayName("GET /users/{id}: 200 и поля UserDto в JSON")
    void getUser_returnsUser() throws Exception {
        given(userService.getUser(USER_ID)).willReturn(UserDto.builder()
                .firstName("John").lastName("Doe").country("NL").photoUrl("http://photo")
                .build());

        mockMvc.perform(get("/api/v1/users/{id}", USER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("John"))
                .andExpect(jsonPath("$.lastName").value("Doe"))
                .andExpect(jsonPath("$.country").value("NL"))
                .andExpect(jsonPath("$.photoUrl").value("http://photo"));
    }

    @Test
    @DisplayName("GET /users/{id}: пользователь не найден -> 404 и код ошибки 1405")
    void getUser_notFound_returnsError1405() throws Exception {
        given(userService.getUser(USER_ID)).willThrow(new UserNotFoundException());

        mockMvc.perform(get("/api/v1/users/{id}", USER_ID))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("1405")));
    }

    @Test
    @DisplayName("GET /users/{id}: id не UUID -> 400, сервис не вызывается")
    void getUser_invalidUuid_returnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/v1/users/{id}", "not-a-uuid"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    // ---------- DELETE /api/v1/users/{id} ----------

    @Test
    @DisplayName("DELETE /users/{id}: 204 и вызов сервиса с нужным id")
    void deleteUser_returnsNoContent() throws Exception {
        mockMvc.perform(delete("/api/v1/users/{id}", USER_ID))
                .andExpect(status().isNoContent());

        verify(userService).deleteUser(USER_ID);
    }

    @Test
    @DisplayName("DELETE /users/{id}: пользователя нет -> 404 и код ошибки 1405")
    void deleteUser_notFound_returnsError1405() throws Exception {
        willThrow(new UserNotFoundException()).given(userService).deleteUser(USER_ID);

        mockMvc.perform(delete("/api/v1/users/{id}", USER_ID))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("1405")));
    }
}

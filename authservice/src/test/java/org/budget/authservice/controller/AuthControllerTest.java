package org.budget.authservice.controller;

import org.budget.authservice.dto.AuthRequest;
import org.budget.authservice.dto.CredentialUpdateRequest;
import org.budget.authservice.dto.JwtResponse;
import org.budget.authservice.dto.RegisterRequest;
import org.budget.authservice.exception.ErrorCreatingRefreshTokenException;
import org.budget.authservice.exception.GlobalExceptionHandler;
import org.budget.authservice.exception.WrongCredentialsException;
import org.budget.authservice.service.AuthService;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    private static final UUID CREDENTIAL_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    @Mock
    private AuthService authService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(authService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    // ---------- POST /api/v1/auth/register ----------

    @Test
    @DisplayName("POST /register: 200, тело запроса разбирается, в ответе оба токена")
    void register_returnsTokens() throws Exception {
        given(authService.register(any(RegisterRequest.class)))
                .willReturn(new JwtResponse("access-token", "refresh-token"));

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "login": "john",
                                  "email": "john@test.local",
                                  "password": "Passw0rd!",
                                  "country": "NL",
                                  "firstName": "John",
                                  "lastName": "Doe",
                                  "photoUrl": null,
                                  "rememberMe": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access-token"))
                .andExpect(jsonPath("$.refreshToken").value("refresh-token"));

        ArgumentCaptor<RegisterRequest> captor = ArgumentCaptor.forClass(RegisterRequest.class);
        verify(authService).register(captor.capture());
        RegisterRequest request = captor.getValue();
        assertThat(request.getLogin()).isEqualTo("john");
        assertThat(request.getEmail()).isEqualTo("john@test.local");
        assertThat(request.getCountry()).isEqualTo("NL");
        assertThat(request.getFirstName()).isEqualTo("John");
        assertThat(request.getRememberMe()).isTrue();
    }

    @Test
    @DisplayName("POST /register: без refresh-токена в ответе его нет (null)")
    void register_withoutRefreshToken() throws Exception {
        given(authService.register(any(RegisterRequest.class)))
                .willReturn(new JwtResponse("access-token", null));

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"login":"john","email":"john@test.local","password":"Passw0rd!",
                                 "country":"NL","firstName":"John","lastName":"Doe","rememberMe":false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access-token"))
                .andExpect(jsonPath("$.refreshToken").doesNotExist());
    }

    // ---------- POST /api/v1/auth/login ----------

    @Test
    @DisplayName("POST /login: 200 и токены")
    void login_returnsTokens() throws Exception {
        given(authService.login(any(AuthRequest.class)))
                .willReturn(new JwtResponse("access-token", "refresh-token"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"login":"john","password":"Passw0rd!","rememberMe":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access-token"))
                .andExpect(jsonPath("$.refreshToken").value("refresh-token"));

        ArgumentCaptor<AuthRequest> captor = ArgumentCaptor.forClass(AuthRequest.class);
        verify(authService).login(captor.capture());
        assertThat(captor.getValue().getLogin()).isEqualTo("john");
        assertThat(captor.getValue().getPassword()).isEqualTo("Passw0rd!");
        assertThat(captor.getValue().getRememberMe()).isTrue();
    }

    @Test
    @DisplayName("POST /login: неверные данные -> 401, код 1403 и понятный текст")
    void login_wrongCredentials_returnsError1403() throws Exception {
        given(authService.login(any(AuthRequest.class))).willThrow(new WrongCredentialsException());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"login":"john","password":"bad","rememberMe":false}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(containsString("1403")))
                .andExpect(jsonPath("$.message").value("Неверный email или пароль"));
    }

    // ---------- PUT /api/v1/auth/update ----------

    @Test
    @DisplayName("PUT /update: 204, данные передаются в сервис")
    void updateCredential_returnsNoContent() throws Exception {
        mockMvc.perform(put("/api/v1/auth/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"login":"john","email":"new@test.local","newPass":"NewPass1!"}
                                """))
                .andExpect(status().isNoContent());

        ArgumentCaptor<CredentialUpdateRequest> captor = ArgumentCaptor.forClass(CredentialUpdateRequest.class);
        verify(authService).updateCredential(captor.capture());
        assertThat(captor.getValue().getLogin()).isEqualTo("john");
        assertThat(captor.getValue().getEmail()).isEqualTo("new@test.local");
        assertThat(captor.getValue().getNewPass()).isEqualTo("NewPass1!");
    }

    @Test
    @DisplayName("PUT /update: неизвестный login -> 401 и код ошибки 1403")
    void updateCredential_unknownLogin_returnsError1403() throws Exception {
        willThrow(new WrongCredentialsException())
                .given(authService).updateCredential(any(CredentialUpdateRequest.class));

        mockMvc.perform(put("/api/v1/auth/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"login":"ghost","email":"x@test.local","newPass":"NewPass1!"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(containsString("1403")));
    }

    // ---------- POST /api/v1/auth/refresh ----------

    @Test
    @DisplayName("POST /refresh: refresh-токен из тела передаётся в сервис")
    void refresh_returnsTokens() throws Exception {
        given(authService.refreshToken("old-refresh"))
                .willReturn(new JwtResponse("new-access", "new-refresh"));

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"old-refresh\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("new-access"))
                .andExpect(jsonPath("$.refreshToken").value("new-refresh"));
    }

    @Test
    @DisplayName("POST /refresh: токен не подошёл -> 401 и код ошибки 1404")
    void refresh_invalidToken_returnsError1404() throws Exception {
        given(authService.refreshToken("bad")).willThrow(new ErrorCreatingRefreshTokenException());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"bad\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(containsString("1404")));
    }

    @Test
    @DisplayName("POST /refresh: без тела -> 400, сервис не вызывается")
    void refresh_missingBody_returnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/auth/refresh"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authService);
    }
}

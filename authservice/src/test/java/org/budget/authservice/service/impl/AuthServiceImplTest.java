package org.budget.authservice.service.impl;

import org.budget.commonaudit.events.BudgetEvents;
import org.springframework.context.ApplicationEventPublisher;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import org.budget.authservice.dto.AuthRequest;
import org.budget.authservice.dto.CredentialUpdateRequest;
import org.budget.authservice.dto.JwtResponse;
import org.budget.authservice.dto.RegisterRequest;
import org.budget.authservice.exception.ErrorCreatingRefreshTokenException;
import org.budget.authservice.exception.WrongCredentialsException;
import org.budget.authservice.model.Credential;
import org.budget.authservice.model.User;
import org.budget.authservice.repository.AuthRepository;
import org.budget.authservice.repository.UserRepository;
import org.budget.authservice.session.InMemorySessionStore;
import org.budget.authservice.service.EmailVerificationSender;
import org.budget.authservice.util.JwtTokenProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final UUID CREDENTIAL_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID USER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @Mock
    private AuthRepository authRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtTokenProvider jwtTokenProvider;
    @Mock
    private EmailVerificationSender emailVerificationSender;
    @Mock
    private ApplicationEventPublisher events;
    @Spy
    private InMemorySessionStore sessions = new InMemorySessionStore();

    @InjectMocks
    private AuthServiceImpl authService;

    // ---------- вспомогательные методы ----------

    /** save() возвращает тот же объект, но с проставленным id (как это делает БД). */
    private void stubSavesAssigningIds() {
        given(authRepository.save(any(Credential.class))).willAnswer(invocation -> {
            Credential credential = invocation.getArgument(0);
            credential.setId(CREDENTIAL_ID);
            return credential;
        });
        given(userRepository.save(any(User.class))).willAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(USER_ID);
            return user;
        });
    }

    private RegisterRequest registerRequest(boolean rememberMe) {
        return new RegisterRequest("john", "john@test.local", "Passw0rd!", "NL",
                "John", "Doe", "http://photo", rememberMe);
    }

    private Credential storedCredential() {
        return Credential.builder()
                .id(CREDENTIAL_ID)
                .login("john")
                .email("john@test.local")
                .password("hashed")
                .build();
    }

    // ---------- register ----------

    @Test
    @DisplayName("register: с rememberMe возвращает оба токена и сохраняет refresh-токен в credential")
    void register_withRememberMe_returnsBothTokens() {
        given(passwordEncoder.encode("Passw0rd!")).willReturn("hashed");
        stubSavesAssigningIds();
        given(jwtTokenProvider.generateRefreshToken(eq(CREDENTIAL_ID), anyString())).willReturn("refresh-token");
        given(jwtTokenProvider.generateAccessToken(eq(CREDENTIAL_ID), eq("john"), anyString(), eq("USER"))).willReturn("access-token");

        JwtResponse result = authService.register(registerRequest(true));

        assertThat(result.getAccessToken()).isEqualTo("access-token");
        assertThat(result.getRefreshToken()).isEqualTo("refresh-token");

        ArgumentCaptor<Credential> credentialCaptor = ArgumentCaptor.forClass(Credential.class);
        verify(authRepository, atLeastOnce()).save(credentialCaptor.capture());
        Credential saved = credentialCaptor.getValue();
        assertThat(saved.getLogin()).isEqualTo("john");
        assertThat(saved.getEmail()).isEqualTo("john@test.local");
        assertThat(sessions.listForUser(CREDENTIAL_ID)).singleElement()
                .satisfies(session -> assertThat(session.refreshHash()).isNotBlank());
        assertThat(saved.getUser()).isNotNull();
    }

    @Test
    @DisplayName("register: пароль сохраняется только в виде хеша")
    void register_storesEncodedPassword() {
        given(passwordEncoder.encode("Passw0rd!")).willReturn("hashed");
        stubSavesAssigningIds();
        given(jwtTokenProvider.generateAccessToken(eq(CREDENTIAL_ID), eq("john"), anyString(), eq("USER"))).willReturn("access-token");

        authService.register(registerRequest(false));

        ArgumentCaptor<Credential> credentialCaptor = ArgumentCaptor.forClass(Credential.class);
        verify(authRepository, atLeastOnce()).save(credentialCaptor.capture());
        assertThat(credentialCaptor.getValue().getPassword())
                .isEqualTo("hashed")
                .isNotEqualTo("Passw0rd!");
    }

    @Test
    @DisplayName("register: данные профиля попадают в User и он связан с credential")
    void register_createsUserFromRequest() {
        given(passwordEncoder.encode("Passw0rd!")).willReturn("hashed");
        stubSavesAssigningIds();
        given(jwtTokenProvider.generateAccessToken(eq(CREDENTIAL_ID), eq("john"), anyString(), eq("USER"))).willReturn("access-token");

        authService.register(registerRequest(false));

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User user = userCaptor.getValue();
        assertThat(user.getFirstName()).isEqualTo("John");
        assertThat(user.getLastName()).isEqualTo("Doe");
        assertThat(user.getCountry()).isEqualTo("NL");
        // groupservice создаст личный счёт по событию user.registered
        verify(events).publishEvent(new BudgetEvents.UserRegistered(CREDENTIAL_ID, user.getBaseCurrency()));
        assertThat(user.getPhotoUrl()).isEqualTo("http://photo");
        assertThat(user.getCredential()).isNotNull();
        assertThat(user.getCredential().getLogin()).isEqualTo("john");
    }

    @Test
    @DisplayName("register: без rememberMe refresh-токен не создаётся")
    void register_withoutRememberMe_returnsNoRefreshToken() {
        given(passwordEncoder.encode("Passw0rd!")).willReturn("hashed");
        stubSavesAssigningIds();
        given(jwtTokenProvider.generateAccessToken(eq(CREDENTIAL_ID), eq("john"), anyString(), eq("USER"))).willReturn("access-token");

        JwtResponse result = authService.register(registerRequest(false));

        assertThat(result.getAccessToken()).isEqualTo("access-token");
        assertThat(result.getRefreshToken()).isNull();
        verify(jwtTokenProvider, never()).generateRefreshToken(any(UUID.class), anyString());

        ArgumentCaptor<Credential> credentialCaptor = ArgumentCaptor.forClass(Credential.class);
        verify(authRepository, atLeastOnce()).save(credentialCaptor.capture());
        assertThat(sessions.listForUser(CREDENTIAL_ID).get(0).refreshHash()).isEmpty();
    }

    // ---------- login ----------

    @Test
    @DisplayName("login: верные данные + rememberMe -> access и refresh токены")
    void login_success_withRememberMe() {
        given(authRepository.findByLoginOrEmail("john", "john")).willReturn(storedCredential());
        given(passwordEncoder.matches("Passw0rd!", "hashed")).willReturn(true);
        given(jwtTokenProvider.generateRefreshToken(eq(CREDENTIAL_ID), anyString())).willReturn("refresh-token");
        given(jwtTokenProvider.generateAccessToken(eq(CREDENTIAL_ID), eq("john"), anyString(), eq("USER"))).willReturn("access-token");

        JwtResponse result = authService.login(new AuthRequest("john", "Passw0rd!", true));

        assertThat(result.getAccessToken()).isEqualTo("access-token");
        assertThat(result.getRefreshToken()).isEqualTo("refresh-token");
    }

    @Test
    @DisplayName("login: верные данные без rememberMe -> только access-токен")
    void login_success_withoutRememberMe() {
        given(authRepository.findByLoginOrEmail("john", "john")).willReturn(storedCredential());
        given(passwordEncoder.matches("Passw0rd!", "hashed")).willReturn(true);
        given(jwtTokenProvider.generateAccessToken(eq(CREDENTIAL_ID), eq("john"), anyString(), eq("USER"))).willReturn("access-token");

        JwtResponse result = authService.login(new AuthRequest("john", "Passw0rd!", false));

        assertThat(result.getAccessToken()).isEqualTo("access-token");
        assertThat(result.getRefreshToken()).isNull();
        verify(jwtTokenProvider, never()).generateRefreshToken(any(UUID.class), anyString());
    }

    @Test
    @DisplayName("login: вход по email, в токен попадает login из credential")
    void login_byEmail_usesCredentialLogin() {
        given(authRepository.findByLoginOrEmail("john@test.local", "john@test.local"))
                .willReturn(storedCredential());
        given(passwordEncoder.matches("Passw0rd!", "hashed")).willReturn(true);
        given(jwtTokenProvider.generateAccessToken(eq(CREDENTIAL_ID), eq("john"), anyString(), eq("USER"))).willReturn("access-token");

        JwtResponse result = authService.login(new AuthRequest("john@test.local", "Passw0rd!", false));

        assertThat(result.getAccessToken()).isEqualTo("access-token");
    }

    @Test
    @DisplayName("login: неверный пароль -> WrongCredentialsException, токены не выдаются")
    void login_wrongPassword_throws() {
        given(authRepository.findByLoginOrEmail("john", "john")).willReturn(storedCredential());
        given(passwordEncoder.matches("bad-password", "hashed")).willReturn(false);

        assertThatThrownBy(() -> authService.login(new AuthRequest("john", "bad-password", true)))
                .isInstanceOf(WrongCredentialsException.class);

        verifyNoInteractions(jwtTokenProvider);
    }

    @Test
    @DisplayName("login: пользователь не найден -> WrongCredentialsException")
    void login_unknownUser_throws() {
        given(authRepository.findByLoginOrEmail("ghost", "ghost")).willReturn(null);

        assertThatThrownBy(() -> authService.login(new AuthRequest("ghost", "whatever", true)))
                .isInstanceOf(WrongCredentialsException.class);

        verifyNoInteractions(passwordEncoder, jwtTokenProvider);
    }

    // ---------- refreshToken ----------

    /** verify(token) возвращает claims refresh-токена пользователя CREDENTIAL_ID в сессии sessionId. */
    @SuppressWarnings("unchecked")
    private void stubValidRefreshToken(String token, String sessionId) {
        Claims claims = mock(Claims.class);
        Jws<Claims> jws = mock(Jws.class);
        given(jws.getPayload()).willReturn(claims);
        given(jwtTokenProvider.verify(token)).willReturn(jws);
        given(jwtTokenProvider.isRefreshToken(claims)).willReturn(true);
        given(jwtTokenProvider.extractUserId(claims)).willReturn(CREDENTIAL_ID);
        given(jwtTokenProvider.extractSessionId(claims)).willReturn(sessionId);
    }

    /** Сессия, в которой последним выдан refreshToken. */
    private String sessionWithRefresh(String refreshToken) throws Exception {
        String sid = sessions.create(CREDENTIAL_ID, "USER").id();
        var digest = java.security.MessageDigest.getInstance("SHA-256");
        sessions.setRefreshHash(sid, java.util.HexFormat.of().formatHex(
                digest.digest(refreshToken.getBytes(java.nio.charset.StandardCharsets.UTF_8))));
        return sid;
    }

    @Test
    @DisplayName("refreshToken: выдаёт новую пару токенов в той же сессии (ротация refresh)")
    void refreshToken_success() throws Exception {
        String sid = sessionWithRefresh("old-refresh");
        stubValidRefreshToken("old-refresh", sid);
        given(authRepository.findById(CREDENTIAL_ID)).willReturn(Optional.of(storedCredential()));
        given(jwtTokenProvider.generateRefreshToken(CREDENTIAL_ID, sid)).willReturn("new-refresh");
        given(jwtTokenProvider.generateAccessToken(CREDENTIAL_ID, "john", sid, "USER")).willReturn("new-access");

        String oldHash = sessions.find(sid).orElseThrow().refreshHash();

        JwtResponse result = authService.refreshToken("old-refresh");

        assertThat(sessions.find(sid).orElseThrow().refreshHash()).isNotEqualTo(oldHash);
        assertThat(result.getAccessToken()).isEqualTo("new-access");
        assertThat(result.getRefreshToken()).isEqualTo("new-refresh");
        assertThat(sessions.find(sid).orElseThrow().refreshHash()).isNotEmpty();
        verify(sessions, org.mockito.Mockito.times(2)).setRefreshHash(eq(sid), anyString()); // подготовка + ротация
    }

    @Test
    @DisplayName("refreshToken: подпись не сходится -> ErrorCreatingRefreshTokenException")
    void refreshToken_invalidSignature_throws() {
        given(jwtTokenProvider.verify("forged")).willThrow(new io.jsonwebtoken.security.SignatureException("bad"));

        assertThatThrownBy(() -> authService.refreshToken("forged"))
                .isInstanceOf(ErrorCreatingRefreshTokenException.class);
        verifyNoInteractions(authRepository);
    }

    @Test
    @DisplayName("refreshToken: сессия завершена или истекла -> ErrorCreatingRefreshTokenException")
    void refreshToken_sessionGone_throws() {
        stubValidRefreshToken("token", "missing-session");

        assertThatThrownBy(() -> authService.refreshToken("token"))
                .isInstanceOf(ErrorCreatingRefreshTokenException.class);
        verifyNoInteractions(authRepository);
    }

    @Test
    @DisplayName("refreshToken: токен уже обменян (в сессии другой хеш) -> исключение")
    void refreshToken_staleToken_throws() throws Exception {
        String sid = sessionWithRefresh("current");
        stubValidRefreshToken("stale", sid);

        assertThatThrownBy(() -> authService.refreshToken("stale"))
                .isInstanceOf(ErrorCreatingRefreshTokenException.class);
        verify(jwtTokenProvider, never()).generateAccessToken(any(), any(), any(), any());
    }

    // ---------- updateCredential ----------

    @Test
    @DisplayName("updateCredential: меняет email и хеш пароля, сохраняет credential")
    void updateCredential_success() {
        Credential credential = storedCredential();
        given(authRepository.findByLogin("john")).willReturn(Optional.of(credential));
        given(passwordEncoder.encode("NewPass1!")).willReturn("new-hash");

        authService.updateCredential(new CredentialUpdateRequest("john", "new@test.local", "NewPass1!"));

        assertThat(credential.getEmail()).isEqualTo("new@test.local");
        assertThat(credential.getPassword()).isEqualTo("new-hash");
        verify(authRepository).save(credential);
    }

    @Test
    @DisplayName("updateCredential: неизвестный login -> WrongCredentialsException, ничего не сохраняется")
    void updateCredential_unknownLogin_throws() {
        given(authRepository.findByLogin("ghost")).willReturn(Optional.empty());

        assertThatThrownBy(() -> authService.updateCredential(
                new CredentialUpdateRequest("ghost", "new@test.local", "NewPass1!")))
                .isInstanceOf(WrongCredentialsException.class);

        verify(authRepository, never()).save(any(Credential.class));
        verifyNoInteractions(passwordEncoder);
    }
}

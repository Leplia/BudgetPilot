package org.budget.authservice.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenProviderTest {

    private static final String SECRET = "test-secret-test-secret-test-secret-1234";
    private static final String OTHER_SECRET = "other-secret-other-secret-other-secret-99";
    private static final UUID USER_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");

    private JwtTokenProvider provider;

    @BeforeEach
    void setUp() {
        provider = createProvider(SECRET, 900, 1_209_600);
    }

    private JwtTokenProvider createProvider(String secret, long accessTtlSeconds, long refreshTtlSeconds) {
        JwtTokenProvider created = new JwtTokenProvider();
        ReflectionTestUtils.setField(created, "secret", secret);
        ReflectionTestUtils.setField(created, "accessTtlSeconds", accessTtlSeconds);
        ReflectionTestUtils.setField(created, "refreshTtlSeconds", refreshTtlSeconds);
        ReflectionTestUtils.setField(created, "issuer", "budget-auth");
        created.init();
        return created;
    }

    @Test
    @DisplayName("access-токен: содержит id, login, сессию, роль, тип access и издателя")
    void accessToken_containsExpectedClaims() {
        String token = provider.generateAccessToken(USER_ID, "john", "sid-1", "USER");

        Claims claims = provider.verify(token).getPayload();

        assertThat(provider.extractUserId(claims)).isEqualTo(USER_ID);
        assertThat(provider.extractLogin(claims)).isEqualTo("john");
        assertThat(provider.extractSessionId(claims)).isEqualTo("sid-1");
        assertThat(claims.get(JwtTokenProvider.CLAIM_ROLE, String.class)).isEqualTo("USER");
        assertThat(provider.isAccessToken(claims)).isTrue();
        assertThat(provider.isRefreshToken(claims)).isFalse();
        assertThat(claims.getIssuer()).isEqualTo("budget-auth");
        assertThat(claims.getExpiration()).isAfter(claims.getIssuedAt());
    }

    @Test
    @DisplayName("refresh-токен: содержит id и тип refresh, login в нём нет")
    void refreshToken_containsExpectedClaims() {
        String token = provider.generateRefreshToken(USER_ID, "sid-1");

        Claims claims = provider.verify(token).getPayload();

        assertThat(provider.extractUserId(claims)).isEqualTo(USER_ID);
        assertThat(provider.isRefreshToken(claims)).isTrue();
        assertThat(provider.extractLogin(claims)).isNull();
    }

    @Test
    @DisplayName("verify: подделанная подпись отклоняется")
    void verify_tamperedSignature_throws() {
        String token = provider.generateAccessToken(USER_ID, "john", "sid-1", "USER");
        int signatureStart = token.lastIndexOf('.') + 1;
        char original = token.charAt(signatureStart);
        char replacement = original == 'A' ? 'B' : 'A';
        String tampered = token.substring(0, signatureStart) + replacement + token.substring(signatureStart + 1);

        assertThatThrownBy(() -> provider.verify(tampered)).isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("verify: токен, подписанный другим секретом, отклоняется")
    void verify_tokenFromOtherSecret_throws() {
        String foreignToken = createProvider(OTHER_SECRET, 900, 1_209_600)
                .generateAccessToken(USER_ID, "john", "sid-1", "USER");

        assertThatThrownBy(() -> provider.verify(foreignToken)).isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("verify: просроченный токен -> ExpiredJwtException")
    void verify_expiredToken_throws() {
        JwtTokenProvider shortLived = createProvider(SECRET, -10, -10);
        String expired = shortLived.generateAccessToken(USER_ID, "john", "sid-1", "USER");

        assertThatThrownBy(() -> provider.verify(expired)).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    @DisplayName("verify: мусорная строка вместо токена отклоняется")
    void verify_garbage_throws() {
        assertThatThrownBy(() -> provider.verify("not-a-jwt")).isInstanceOf(JwtException.class);
    }
}

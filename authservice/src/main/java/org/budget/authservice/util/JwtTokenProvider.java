package org.budget.authservice.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * Выпуск и проверка JWT (HS256).
 * Access-токен: sub — id учётной записи, sid — id сессии в Redis, role — роль, type=access.
 * Refresh-токен: sub, sid, type=refresh. Токен действует, только пока жива его сессия.
 */
@Component
public class JwtTokenProvider {
    public static final String CLAIM_SESSION = "sid";
    public static final String CLAIM_ROLE = "role";
    public static final String CLAIM_TYPE = "type";

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.access-ttl-seconds:900}")
    private long accessTtlSeconds;

    @Value("${jwt.refresh-ttl-seconds:1209600}")
    private long refreshTtlSeconds;

    @Value("${jwt.issuer:budget-auth}")
    private String issuer;

    private SecretKey key;
    private Duration accessTtl;
    private Duration refreshTtl;

    @PostConstruct
    void init() {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTtl = Duration.ofSeconds(accessTtlSeconds);
        this.refreshTtl = Duration.ofSeconds(refreshTtlSeconds);
    }

    public String generateAccessToken(UUID userId, String login, String sessionId, String role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(userId.toString())
                .claim("login", login)
                .claim(CLAIM_SESSION, sessionId)
                .claim(CLAIM_ROLE, role)
                .claim(CLAIM_TYPE, "access")
                .issuer(issuer)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(accessTtl)))
                .signWith(key)
                .compact();
    }

    public String generateRefreshToken(UUID userId, String sessionId) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(userId.toString())
                .claim(CLAIM_SESSION, sessionId)
                .claim(CLAIM_TYPE, "refresh")
                .id(UUID.randomUUID().toString()) // каждый refresh-токен уникален, даже выпущенный в ту же секунду
                .issuer(issuer)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(refreshTtl)))
                .signWith(key)
                .compact();
    }

    public Jws<Claims> verify(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token);
    }

    public UUID extractUserId(Claims claims) {
        return UUID.fromString(claims.getSubject());
    }

    public String extractLogin(Claims claims) {
        return claims.get("login", String.class);
    }

    public String extractSessionId(Claims claims) {
        return claims.get(CLAIM_SESSION, String.class);
    }

    public long getAccessTtlSeconds() {
        return accessTtlSeconds;
    }

    public boolean isRefreshToken(Claims claims) {
        return "refresh".equals(claims.get(CLAIM_TYPE, String.class));
    }

    public boolean isAccessToken(Claims claims) {
        return "access".equals(claims.get(CLAIM_TYPE, String.class));
    }
}

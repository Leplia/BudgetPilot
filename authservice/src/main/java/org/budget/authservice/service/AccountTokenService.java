package org.budget.authservice.service;

import lombok.RequiredArgsConstructor;
import org.budget.authservice.exception.ApiException;
import org.budget.authservice.model.AccountToken;
import org.budget.authservice.model.AccountTokenType;
import org.budget.authservice.repository.AccountTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/** Выпуск и проверка одноразовых токенов для ссылок из писем. */
@Service
@RequiredArgsConstructor
@Transactional
public class AccountTokenService {
    static final Duration VERIFY_EMAIL_TTL = Duration.ofHours(24);
    static final Duration RESET_PASSWORD_TTL = Duration.ofHours(1);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AccountTokenRepository tokenRepository;

    /** Выпускает новый токен (предыдущие такого же типа гасятся) и возвращает его в открытом виде для ссылки. */
    public String issue(UUID credentialId, AccountTokenType type, String newEmail) {
        Instant now = Instant.now();
        tokenRepository.invalidateActive(credentialId, type, now);

        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        AccountToken token = new AccountToken();
        token.setCredentialId(credentialId);
        token.setType(type);
        token.setTokenHash(hash(raw));
        token.setNewEmail(newEmail);
        token.setCreatedAt(now);
        token.setExpiresAt(now.plus(type == AccountTokenType.RESET_PASSWORD ? RESET_PASSWORD_TTL : VERIFY_EMAIL_TTL));
        tokenRepository.save(token);
        return raw;
    }

    /** Проверяет токен и помечает его использованным. Неверный, просроченный или повторный → 400. */
    public AccountToken consume(String raw, AccountTokenType type) {
        AccountToken token = tokenRepository.findByTokenHash(hash(raw == null ? "" : raw.trim()))
                .filter(t -> t.getType() == type)
                .orElseThrow(() -> ApiException.badRequest("INVALID_TOKEN", "Ссылка недействительна"));
        Instant now = Instant.now();
        if (token.getUsedAt() != null || token.getExpiresAt().isBefore(now)) {
            throw ApiException.badRequest("INVALID_TOKEN", "Ссылка устарела, запросите новую");
        }
        token.setUsedAt(now);
        return token;
    }

    static String hash(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 недоступен", e);
        }
    }
}

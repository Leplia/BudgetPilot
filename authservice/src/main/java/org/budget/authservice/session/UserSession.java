package org.budget.authservice.session;

import java.time.Instant;
import java.util.UUID;

/**
 * Активная пользовательская сессия. Создаётся при входе, хранится в Redis с TTL.
 * Пока сессия есть в Redis, JWT с её sid принимается; после выхода, отзыва или истечения TTL — нет.
 */
public record UserSession(
        String id,
        UUID userId,
        String role,
        String refreshHash,
        Instant createdAt,
        Instant lastSeenAt,
        long ttlSeconds) {
}

package org.budget.authservice.session;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Хранилище активных сессий. Рабочая реализация — {@link RedisSessionStore}. */
public interface SessionStore {

    /** Новая сессия пользователя с TTL из настроек. */
    UserSession create(UUID userId, String role);

    /** Сессия, если она существует и не истекла. */
    Optional<UserSession> find(String sessionId);

    /** Продлевает TTL сессии и отмечает активность (скользящее время жизни). */
    void touch(String sessionId);

    /** Сохраняет хеш текущего refresh-токена сессии (при выдаче и ротации). */
    void setRefreshHash(String sessionId, String refreshHash);

    /** Завершает одну сессию (выход). */
    void delete(String sessionId);

    /** Завершает все сессии пользователя, кроме exceptSessionId (может быть null). Возвращает число завершённых. */
    int deleteAllForUser(UUID userId, String exceptSessionId);

    /** Активные сессии пользователя. */
    List<UserSession> listForUser(UUID userId);
}

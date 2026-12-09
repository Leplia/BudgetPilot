package org.budget.authservice.session;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/**
 * Сессии в Redis.
 * session:{sid}      — hash: userId, role, refreshHash, createdAt, lastSeenAt; TTL = время жизни сессии;
 * user-sessions:{id} — set из sid пользователя, чтобы завершать все его сессии (смена пароля, удаление).
 * Истёкшая сессия удаляется самим Redis по TTL.
 */
@Slf4j
@Component
public class RedisSessionStore implements SessionStore {
    private static final String SESSION = "session:";
    private static final String USER_SESSIONS = "user-sessions:";

    private final StringRedisTemplate redis;
    private final Duration ttl;
    private final Clock clock;

    public RedisSessionStore(StringRedisTemplate redis,
                             @Value("${app.security.session-ttl-seconds}") long ttlSeconds,
                             Clock clock) {
        this.redis = redis;
        this.ttl = Duration.ofSeconds(ttlSeconds);
        this.clock = clock;
    }

    @Override
    public UserSession create(UUID userId, String role) {
        String sid = UUID.randomUUID().toString();
        String now = clock.instant().toString();
        String key = SESSION + sid;
        redis.opsForHash().putAll(key, Map.of(
                "userId", userId.toString(),
                "role", role,
                "refreshHash", "",
                "createdAt", now,
                "lastSeenAt", now));
        redis.expire(key, ttl);
        redis.opsForSet().add(USER_SESSIONS + userId, sid);
        redis.expire(USER_SESSIONS + userId, ttl);
        log.info("Сессия {} создана для пользователя {} (TTL {} с)", sid, userId, ttl.toSeconds());
        return find(sid).orElseThrow();
    }

    @Override
    public Optional<UserSession> find(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return Optional.empty();
        }
        String key = SESSION + sessionId;
        Map<Object, Object> data = redis.opsForHash().entries(key);
        if (data.isEmpty()) {
            return Optional.empty();
        }
        Long ttlLeft = redis.getExpire(key);
        return Optional.of(new UserSession(
                sessionId,
                UUID.fromString((String) data.get("userId")),
                (String) data.get("role"),
                (String) data.get("refreshHash"),
                Instant.parse((String) data.get("createdAt")),
                Instant.parse((String) data.get("lastSeenAt")),
                ttlLeft == null ? -1 : ttlLeft));
    }

    @Override
    public void touch(String sessionId) {
        String key = SESSION + sessionId;
        if (Boolean.TRUE.equals(redis.expire(key, ttl))) {
            redis.opsForHash().put(key, "lastSeenAt", clock.instant().toString());
        }
    }

    @Override
    public void setRefreshHash(String sessionId, String refreshHash) {
        redis.opsForHash().put(SESSION + sessionId, "refreshHash", refreshHash);
    }

    @Override
    public void delete(String sessionId) {
        find(sessionId).ifPresent(s -> redis.opsForSet().remove(USER_SESSIONS + s.userId(), sessionId));
        redis.delete(SESSION + sessionId);
        log.info("Сессия {} завершена", sessionId);
    }

    @Override
    public int deleteAllForUser(UUID userId, String exceptSessionId) {
        Set<String> ids = redis.opsForSet().members(USER_SESSIONS + userId);
        int removed = 0;
        for (String sid : ids == null ? Set.<String>of() : ids) {
            if (sid.equals(exceptSessionId)) {
                continue;
            }
            redis.delete(SESSION + sid);
            redis.opsForSet().remove(USER_SESSIONS + userId, sid);
            removed++;
        }
        log.info("Завершено сессий пользователя {}: {}", userId, removed);
        return removed;
    }

    @Override
    public List<UserSession> listForUser(UUID userId) {
        Set<String> ids = redis.opsForSet().members(USER_SESSIONS + userId);
        List<UserSession> result = new ArrayList<>();
        for (String sid : ids == null ? Set.<String>of() : ids) {
            Optional<UserSession> session = find(sid);
            if (session.isPresent()) {
                result.add(session.get());
            } else {
                redis.opsForSet().remove(USER_SESSIONS + userId, sid); // истекла по TTL
            }
        }
        result.sort(Comparator.comparing(UserSession::createdAt));
        return result;
    }
}

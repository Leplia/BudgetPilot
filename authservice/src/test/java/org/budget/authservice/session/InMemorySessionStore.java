package org.budget.authservice.session;

import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Хранилище сессий для тестов вместо Redis: та же логика, данные в памяти. {@link #expire} имитирует истечение TTL. */
@Primary
@Component
public class InMemorySessionStore implements SessionStore {
    private static final long TTL = 1800;
    private final Map<String, UserSession> sessions = new ConcurrentHashMap<>();

    @Override
    public UserSession create(UUID userId, String role) {
        Instant now = Instant.now();
        UserSession s = new UserSession(UUID.randomUUID().toString(), userId, role, "", now, now, TTL);
        sessions.put(s.id(), s);
        return s;
    }

    @Override
    public Optional<UserSession> find(String sessionId) {
        return sessionId == null ? Optional.empty() : Optional.ofNullable(sessions.get(sessionId));
    }

    @Override
    public void touch(String sessionId) {
        sessions.computeIfPresent(sessionId, (k, s) -> new UserSession(s.id(), s.userId(), s.role(), s.refreshHash(),
                s.createdAt(), Instant.now(), TTL));
    }

    @Override
    public void setRefreshHash(String sessionId, String refreshHash) {
        sessions.computeIfPresent(sessionId, (k, s) -> new UserSession(s.id(), s.userId(), s.role(), refreshHash,
                s.createdAt(), s.lastSeenAt(), s.ttlSeconds()));
    }

    @Override
    public void delete(String sessionId) {
        sessions.remove(sessionId);
    }

    @Override
    public int deleteAllForUser(UUID userId, String exceptSessionId) {
        List<String> ids = sessions.values().stream()
                .filter(s -> s.userId().equals(userId) && !s.id().equals(exceptSessionId))
                .map(UserSession::id).toList();
        ids.forEach(sessions::remove);
        return ids.size();
    }

    @Override
    public List<UserSession> listForUser(UUID userId) {
        return sessions.values().stream().filter(s -> s.userId().equals(userId))
                .sorted(Comparator.comparing(UserSession::createdAt)).toList();
    }

    /** Имитация истечения TTL в Redis. */
    public void expire(String sessionId) {
        sessions.remove(sessionId);
    }

    public void clear() {
        sessions.clear();
    }
}

package org.budget.authservice.service.impl;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.budget.authservice.dto.account.AccountDtos.*;
import org.budget.authservice.exception.ApiException;
import org.budget.authservice.model.AccountRole;
import org.budget.authservice.model.Credential;
import org.budget.authservice.repository.AuthRepository;
import org.budget.authservice.service.SessionService;
import org.budget.authservice.session.SessionStore;
import org.budget.authservice.session.UserSession;
import org.budget.authservice.util.JwtTokenProvider;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class SessionServiceImpl implements SessionService {
    private final JwtTokenProvider jwt;
    private final SessionStore sessions;
    private final AuthRepository authRepository;

    @Override
    public SessionInfo validate(String accessToken) {
        Claims claims;
        try {
            claims = jwt.verify(accessToken).getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            throw ApiException.unauthorized("TOKEN_INVALID", "Недействительный токен, войдите снова");
        }
        if (!jwt.isAccessToken(claims)) {
            throw ApiException.unauthorized("TOKEN_INVALID", "Нужен access-токен");
        }
        UUID userId = jwt.extractUserId(claims);
        String sid = jwt.extractSessionId(claims);
        UserSession session = sessions.find(sid)
                .filter(s -> s.userId().equals(userId))
                .orElseThrow(() -> {
                    log.info("Отклонён токен пользователя {}: сессия {} не активна", userId, sid);
                    return ApiException.unauthorized("SESSION_EXPIRED", "Сессия завершена, войдите снова");
                });
        sessions.touch(sid);
        return new SessionInfo(userId, sid, session.role(), jwt.extractLogin(claims));
    }

    @Override
    public List<SessionResponse> mySessions(UUID userId, String currentSessionId) {
        return sessions.listForUser(userId).stream()
                .map(s -> SessionResponse.of(s, currentSessionId))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdminUserResponse> listUsers() {
        return authRepository.findAll(Sort.by("email")).stream()
                .map(c -> new AdminUserResponse(UserResponse.of(c), sessions.listForUser(c.getId()).size()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SessionResponse> userSessions(UUID userId) {
        findCredential(userId);
        return mySessions(userId, null);
    }

    @Override
    @Transactional(readOnly = true)
    public int terminateSessions(UUID userId) {
        findCredential(userId);
        return sessions.deleteAllForUser(userId, null);
    }

    @Override
    @Transactional
    public UserResponse changeRole(UUID userId, String role) {
        Credential c = findCredential(userId);
        c.setRole(AccountRole.valueOf(role));
        sessions.deleteAllForUser(userId, null);
        log.info("Роль пользователя {} изменена на {}", userId, role);
        return UserResponse.of(c);
    }

    private Credential findCredential(UUID userId) {
        return authRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "Пользователь не найден"));
    }
}

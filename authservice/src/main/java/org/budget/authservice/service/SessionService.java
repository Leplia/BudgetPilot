package org.budget.authservice.service;

import org.budget.authservice.dto.account.AccountDtos.*;

import java.util.List;
import java.util.UUID;

/** Проверка токенов и управление активными сессиями. */
public interface SessionService {

    /**
     * Проверка для шлюза: подпись и срок JWT, тип access и наличие активной сессии в Redis.
     * Валидный JWT без сессии отклоняется (401 SESSION_EXPIRED). При успехе TTL сессии продлевается.
     */
    SessionInfo validate(String accessToken);

    List<SessionResponse> mySessions(UUID userId, String currentSessionId);

    // ---- администратор ----

    List<AdminUserResponse> listUsers();

    List<SessionResponse> userSessions(UUID userId);

    /** Принудительный выход пользователя на всех устройствах. */
    int terminateSessions(UUID userId);

    /** Меняет роль; сессии пользователя завершаются, новая роль действует после входа. */
    UserResponse changeRole(UUID userId, String role);
}

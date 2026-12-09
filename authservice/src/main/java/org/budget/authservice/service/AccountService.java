package org.budget.authservice.service;

import org.budget.authservice.dto.account.AccountDtos.*;

import java.util.List;
import java.util.UUID;

/**
 * Аккаунт текущего пользователя и ссылки из писем.
 * credentialId — id из токена (заголовок X-User-Id от gateway).
 */
public interface AccountService {

    /** Завершает текущую сессию; если sessionId не передан — все сессии пользователя. */
    void logout(UUID credentialId, String sessionId);

    /** Всегда завершается успешно, даже если email не найден, чтобы нельзя было перебирать адреса. */
    void forgotPassword(String email);

    void resetPassword(ResetPasswordRequest request);

    void verifyEmail(String token);

    UserResponse me(UUID credentialId);

    UserResponse updateMe(UUID credentialId, UpdateProfileRequest request);

    void changeEmail(UUID credentialId, ChangeEmailRequest request);

    /** Меняет пароль и завершает остальные сессии пользователя (текущая остаётся). */
    void changePassword(UUID credentialId, String currentSessionId, ChangePasswordRequest request);

    void deleteMe(UUID credentialId);

    // ---- внутренние ----

    List<UserResponse> findByIds(List<UUID> credentialIds);
}

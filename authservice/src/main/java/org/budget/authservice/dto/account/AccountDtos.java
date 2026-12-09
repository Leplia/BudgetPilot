package org.budget.authservice.dto.account;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.budget.authservice.model.Credential;
import org.budget.authservice.model.User;
import org.budget.authservice.session.UserSession;

import java.time.Instant;
import java.util.UUID;

/** Запросы и ответы эндпоинтов аккаунта (профиль, email, пароль, ссылки из писем). */
public final class AccountDtos {
    private AccountDtos() {
    }

    public record ForgotPasswordRequest(
            @NotBlank(message = "Укажите email") String email) {
    }

    public record ResetPasswordRequest(
            @NotBlank(message = "Нет токена из письма") String token,
            @NotBlank(message = "Укажите новый пароль")
            @Size(min = 8, max = 128, message = "Пароль должен быть от 8 до 128 символов") String newPassword) {
    }

    public record VerifyEmailRequest(
            @NotBlank(message = "Нет токена из письма") String token) {
    }

    public record ChangeEmailRequest(
            @NotBlank(message = "Укажите новый email") @Email(message = "Некорректный email") String newEmail,
            @NotBlank(message = "Введите текущий пароль") String password) {
    }

    public record ChangePasswordRequest(
            @NotBlank(message = "Введите текущий пароль") String currentPassword,
            @NotBlank(message = "Укажите новый пароль")
            @Size(min = 8, max = 128, message = "Пароль должен быть от 8 до 128 символов") String newPassword) {
    }

    /** PATCH /users/me: поле со значением null не меняется. */
    public record UpdateProfileRequest(
            @Pattern(regexp = ".*\\S.*", message = "Имя не может быть пустым")
            @Size(max = 100, message = "Имя не длиннее 100 символов") String firstName,
            @Pattern(regexp = ".*\\S.*", message = "Фамилия не может быть пустой")
            @Size(max = 100, message = "Фамилия не длиннее 100 символов") String lastName,
            @Pattern(regexp = "^[A-Z]{2}$", message = "Страна — код ISO 3166-1 alpha-2, например RU") String country,
            @Pattern(regexp = "^[A-Z]{3}$", message = "Валюта — код ISO 4217, например RUB") String baseCurrency,
            @Pattern(regexp = "^#[0-9a-fA-F]{6}$", message = "Цвет в формате #RRGGBB") String avatarColor) {
    }

    /**
     * Пользователь для фронта. id — это id из токена (sub), его же gateway передаёт в X-User-Id
     * и по нему пользователь известен остальным сервисам.
     */
    public record UserResponse(
            UUID id,
            String login,
            String firstName,
            String lastName,
            String email,
            boolean emailVerified,
            String country,
            String baseCurrency,
            String avatarColor,
            String photoUrl,
            String role,
            Instant createdAt) {

        public static UserResponse of(Credential c) {
            User u = c.getUser();
            return new UserResponse(c.getId(), c.getLogin(),
                    u == null ? null : u.getFirstName(),
                    u == null ? null : u.getLastName(),
                    c.getEmail(), c.isEmailVerified(),
                    u == null ? null : u.getCountry(),
                    u == null ? null : u.getBaseCurrency(),
                    u == null ? null : u.getAvatarColor(),
                    u == null ? null : u.getPhotoUrl(),
                    c.getRole().name(),
                    u == null ? null : u.getCreatedAt());
        }
    }

    // ------------------------------------------------------------------ сессии

    /** POST /internal/sessions/validate: проверка токена шлюзом. */
    public record ValidateTokenRequest(@NotBlank(message = "Нет токена") String token) {
    }

    /** Результат проверки: кто выполняет запрос. Шлюз передаёт это сервисам в заголовках X-User-*. */
    public record SessionInfo(UUID userId, String sessionId, String role, String login) {
    }

    /** Активная сессия пользователя. */
    public record SessionResponse(String id, Instant createdAt, Instant lastSeenAt, long expiresInSeconds,
                                  boolean current) {
        public static SessionResponse of(UserSession s, String currentSessionId) {
            return new SessionResponse(s.id(), s.createdAt(), s.lastSeenAt(), s.ttlSeconds(),
                    s.id().equals(currentSessionId));
        }
    }

    // ------------------------------------------------------------ администратор

    public record AdminUserResponse(UserResponse user, int activeSessions) {
    }

    public record ChangeRoleRequest(
            @NotBlank(message = "Укажите роль")
            @Pattern(regexp = "^(USER|ADMIN)$", message = "Роль: USER или ADMIN") String role) {
    }
}

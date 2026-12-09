package org.budget.authservice.dto;

import jakarta.validation.constraints.NotBlank;

/** POST /auth/refresh: обмен refresh-токена на новую пару. */
public record RefreshRequest(@NotBlank(message = "Нет refresh-токена") String refreshToken) {
}

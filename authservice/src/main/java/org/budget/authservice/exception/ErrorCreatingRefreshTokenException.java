package org.budget.authservice.exception;

/** Refresh-токен неверный, просрочен или отозван: нужно войти заново. */
public class ErrorCreatingRefreshTokenException extends RuntimeException {
    public ErrorCreatingRefreshTokenException() {
        super("Сессия истекла, войдите снова");
    }
}

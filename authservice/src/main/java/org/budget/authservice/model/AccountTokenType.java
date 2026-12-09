package org.budget.authservice.model;

public enum AccountTokenType {
    /** Подтверждение email после регистрации или смены адреса */
    VERIFY_EMAIL,
    /** Сброс пароля по ссылке из письма */
    RESET_PASSWORD
}

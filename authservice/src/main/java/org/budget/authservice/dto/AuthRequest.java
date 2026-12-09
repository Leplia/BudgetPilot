package org.budget.authservice.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Вход: фронт присылает email, старые клиенты — login. Подходит и логин, и email. */
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class AuthRequest {
    private String login;
    private String email;
    private String password;
    private Boolean rememberMe;

    public AuthRequest(String login, String password, Boolean rememberMe) {
        this(login, null, password, rememberMe);
    }

    /** login, а если его нет — email. */
    public String identifier() {
        return login != null && !login.isBlank() ? login.trim() : email == null ? null : email.trim();
    }

    /** По умолчанию сессия запоминается (выдаётся refresh-токен). */
    public boolean rememberMeOrDefault() {
        return rememberMe == null || rememberMe;
    }
}

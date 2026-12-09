package org.budget.authservice.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class RegisterRequest {
    @Size(max = 100, message = "Логин не длиннее 100 символов")
    private String login;

    @NotBlank(message = "Укажите email")
    @Email(message = "Некорректный email")
    private String email;

    @NotBlank(message = "Укажите пароль")
    @Size(min = 8, max = 128, message = "Пароль должен быть от 8 до 128 символов")
    private String password;

    @NotBlank(message = "Укажите страну")
    @Pattern(regexp = "^[A-Za-z]{2}$", message = "Страна — код ISO 3166-1 alpha-2, например RU")
    private String country;

    @NotBlank(message = "Укажите имя")
    @Size(max = 100, message = "Имя не длиннее 100 символов")
    private String firstName;

    @NotBlank(message = "Укажите фамилию")
    @Size(max = 100, message = "Фамилия не длиннее 100 символов")
    private String lastName;

    private String photoUrl;
    private Boolean rememberMe;

    /** По умолчанию сессия запоминается (выдаётся refresh-токен). */
    public boolean rememberMeOrDefault() {
        return rememberMe == null || rememberMe;
    }
}

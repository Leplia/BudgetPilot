package org.budget.authservice.dto;

import lombok.*;
import org.budget.authservice.dto.account.AccountDtos.UserResponse;

/** Ответ register / login / refresh: { accessToken, refreshToken, expiresIn, user }. */
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class JwtResponse {
    private String accessToken;
    private String refreshToken;
    /** Срок жизни access-токена в секундах. */
    private Long expiresIn;
    private UserResponse user;

    public JwtResponse(String accessToken, String refreshToken) {
        this(accessToken, refreshToken, null, null);
    }
}

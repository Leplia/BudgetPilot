package org.budget.authservice.service;

import org.budget.authservice.dto.AuthRequest;
import org.budget.authservice.dto.CredentialUpdateRequest;
import org.budget.authservice.dto.JwtResponse;
import org.budget.authservice.dto.RegisterRequest;

public interface AuthService {
    JwtResponse register(RegisterRequest registerRequest);

    JwtResponse login(AuthRequest authRequest);

    /** Проверяет refresh-токен, выпускает новую пару и сохраняет новый refresh (ротация). */
    JwtResponse refreshToken(String refreshToken);

    void updateCredential(CredentialUpdateRequest credentialUpdateRequest);
}

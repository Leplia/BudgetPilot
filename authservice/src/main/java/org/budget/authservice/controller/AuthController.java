package org.budget.authservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.budget.authservice.dto.*;
import org.budget.authservice.service.AuthService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService authService;

    @PostMapping("/register")
    public ResponseEntity<JwtResponse> register(@Valid @RequestBody RegisterRequest registerRequest) {
        return ResponseEntity.ok(authService.register(registerRequest));
    }

    @PostMapping("/login")
    public ResponseEntity<JwtResponse> login(@RequestBody AuthRequest authRequest) {
        return ResponseEntity.ok(authService.login(authRequest));
    }

    /** Старый эндпоинт смены email и пароля; через gateway не публикуется. */
    @PutMapping("/update")
    public ResponseEntity<Void> update(@RequestBody CredentialUpdateRequest credentialUpdateRequest) {
        authService.updateCredential(credentialUpdateRequest);
        return ResponseEntity.noContent().build();
    }

    /** Публичный: gateway не проверяет JWT, токен проверяется здесь. */
    @PostMapping("/refresh")
    public ResponseEntity<JwtResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return ResponseEntity.ok(authService.refreshToken(request.refreshToken()));
    }
}

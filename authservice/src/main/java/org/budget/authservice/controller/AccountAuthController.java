package org.budget.authservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.budget.authservice.dto.account.AccountDtos.ForgotPasswordRequest;
import org.budget.authservice.dto.account.AccountDtos.ResetPasswordRequest;
import org.budget.authservice.dto.account.AccountDtos.VerifyEmailRequest;
import org.budget.authservice.service.AccountService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/** Выход, сброс пароля и подтверждение email. Регистрация, вход и refresh — в AuthController. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/auth")
public class AccountAuthController {
    private final AccountService accountService;

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestHeader("X-User-Id") UUID userId,
                                       @RequestHeader(value = "X-Session-Id", required = false) String sessionId) {
        accountService.logout(userId, sessionId);
        return ResponseEntity.noContent().build();
    }

    /** Всегда 204, даже если email не найден. */
    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        accountService.forgotPassword(request.email());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        accountService.resetPassword(request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/verify-email")
    public ResponseEntity<Void> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        accountService.verifyEmail(request.token());
        return ResponseEntity.noContent().build();
    }
}

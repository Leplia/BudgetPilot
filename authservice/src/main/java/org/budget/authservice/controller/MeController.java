package org.budget.authservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.budget.authservice.dto.account.AccountDtos.ChangeEmailRequest;
import org.budget.authservice.dto.account.AccountDtos.ChangePasswordRequest;
import org.budget.authservice.dto.account.AccountDtos.UpdateProfileRequest;
import org.budget.authservice.dto.account.AccountDtos.UserResponse;
import org.budget.authservice.dto.account.AccountDtos.SessionResponse;
import org.budget.authservice.service.AccountService;
import org.budget.authservice.service.SessionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Профиль текущего пользователя. Путь /me точнее, чем /{id} из UserController,
 * поэтому Spring выбирает этот контроллер.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/users/me")
public class MeController {
    private static final String USER_HEADER = "X-User-Id";
    private static final String SESSION_HEADER = "X-Session-Id";

    private final AccountService accountService;
    private final SessionService sessionService;

    @GetMapping
    public UserResponse me(@RequestHeader(USER_HEADER) UUID userId) {
        return accountService.me(userId);
    }

    @PatchMapping
    public UserResponse update(@RequestHeader(USER_HEADER) UUID userId,
                               @Valid @RequestBody UpdateProfileRequest request) {
        return accountService.updateMe(userId, request);
    }

    /** Email меняется после перехода по ссылке из письма на новый адрес. */
    @PostMapping("/email")
    public ResponseEntity<Void> changeEmail(@RequestHeader(USER_HEADER) UUID userId,
                                            @Valid @RequestBody ChangeEmailRequest request) {
        accountService.changeEmail(userId, request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/password")
    public ResponseEntity<Void> changePassword(@RequestHeader(USER_HEADER) UUID userId,
                                               @RequestHeader(value = SESSION_HEADER, required = false) String sessionId,
                                               @Valid @RequestBody ChangePasswordRequest request) {
        accountService.changePassword(userId, sessionId, request);
        return ResponseEntity.noContent().build();
    }

    /** Активные сессии (устройства) текущего пользователя. */
    @GetMapping("/sessions")
    public List<SessionResponse> sessions(@RequestHeader(USER_HEADER) UUID userId,
                                          @RequestHeader(value = SESSION_HEADER, required = false) String sessionId) {
        return sessionService.mySessions(userId, sessionId);
    }

    @DeleteMapping
    public ResponseEntity<Void> delete(@RequestHeader(USER_HEADER) UUID userId) {
        accountService.deleteMe(userId);
        return ResponseEntity.noContent().build();
    }
}

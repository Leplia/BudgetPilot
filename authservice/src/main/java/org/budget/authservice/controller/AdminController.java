package org.budget.authservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.budget.authservice.dto.account.AccountDtos.*;
import org.budget.authservice.exception.ApiException;
import org.budget.authservice.service.SessionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Операции администратора. Роль проверяет шлюз (доступ к /api/admin только для ADMIN)
 * и ещё раз сервис по заголовку X-User-Role, который шлюз ставит после проверки токена и сессии.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/admin")
public class AdminController {
    private static final String ROLE_HEADER = "X-User-Role";

    private final SessionService sessionService;

    @GetMapping("/users")
    public List<AdminUserResponse> users(@RequestHeader(value = ROLE_HEADER, required = false) String role) {
        requireAdmin(role);
        return sessionService.listUsers();
    }

    @GetMapping("/users/{userId}/sessions")
    public List<SessionResponse> sessions(@RequestHeader(value = ROLE_HEADER, required = false) String role,
                                          @PathVariable UUID userId) {
        requireAdmin(role);
        return sessionService.userSessions(userId);
    }

    @DeleteMapping("/users/{userId}/sessions")
    public Map<String, Integer> terminate(@RequestHeader(value = ROLE_HEADER, required = false) String role,
                                          @PathVariable UUID userId) {
        requireAdmin(role);
        return Map.of("terminated", sessionService.terminateSessions(userId));
    }

    @PatchMapping("/users/{userId}/role")
    public UserResponse changeRole(@RequestHeader(value = ROLE_HEADER, required = false) String role,
                                   @PathVariable UUID userId, @Valid @RequestBody ChangeRoleRequest request) {
        requireAdmin(role);
        return sessionService.changeRole(userId, request.role());
    }

    private static void requireAdmin(String role) {
        if (!"ADMIN".equals(role)) {
            throw ApiException.forbidden("Операция доступна только администратору");
        }
    }
}

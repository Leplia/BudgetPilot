package org.budget.authservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.budget.authservice.dto.account.AccountDtos.SessionInfo;
import org.budget.authservice.dto.account.AccountDtos.ValidateTokenRequest;
import org.budget.authservice.service.SessionService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Проверка токена для шлюза (REST). Шлюз вызывает её перед каждым защищённым запросом
 * и передаёт результат сервисам в заголовках X-User-Id, X-User-Role, X-Session-Id.
 */
@RestController
@RequiredArgsConstructor
public class InternalSessionController {
    private final SessionService sessionService;

    @PostMapping("/internal/sessions/validate")
    public SessionInfo validate(@Valid @RequestBody ValidateTokenRequest request) {
        return sessionService.validate(request.token());
    }
}

package org.budget.authservice.service;

import lombok.RequiredArgsConstructor;
import org.budget.authservice.model.AccountTokenType;
import org.budget.authservice.notification.AccountNotifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Выпускает токен подтверждения email и отправляет ссылку /verify-email?token=... */
@Component
@RequiredArgsConstructor
public class EmailVerificationSender {
    private final AccountTokenService tokenService;
    private final AccountNotifier notifier;

    @Value("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    /**
     * @param newEmail адрес, на который меняется email, или null — подтвердить текущий
     * @param sendTo   куда отправить письмо
     */
    public void send(UUID credentialId, String newEmail, String sendTo) {
        String token = tokenService.issue(credentialId, AccountTokenType.VERIFY_EMAIL, newEmail);
        notifier.sendEmailVerification(sendTo, frontendUrl + "/verify-email?token=" + token);
    }
}

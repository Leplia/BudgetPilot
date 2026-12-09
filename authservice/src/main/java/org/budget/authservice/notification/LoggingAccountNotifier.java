package org.budget.authservice.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Пока нет почтового сервиса, ссылки пишутся в лог — их можно скопировать оттуда для проверки.
 * TODO: заменить на отправку через SMTP (spring-boot-starter-mail) или notificationservice.
 */
@Component
public class LoggingAccountNotifier implements AccountNotifier {
    private static final Logger log = LoggerFactory.getLogger(LoggingAccountNotifier.class);

    @Override
    public void sendEmailVerification(String email, String link) {
        log.info("[mail] Подтверждение email для {}: {}", email, link);
    }

    @Override
    public void sendPasswordReset(String email, String link) {
        log.info("[mail] Сброс пароля для {}: {}", email, link);
    }
}

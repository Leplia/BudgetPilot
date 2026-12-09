package org.budget.authservice.notification;

/** Отправка писем со ссылками. Реальная почта пока не подключена. */
public interface AccountNotifier {

    void sendEmailVerification(String email, String link);

    void sendPasswordReset(String email, String link);
}

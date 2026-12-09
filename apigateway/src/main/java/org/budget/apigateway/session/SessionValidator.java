package org.budget.apigateway.session;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

/**
 * Проверка сессии в authservice: POST /internal/sessions/validate.
 * Валидный JWT без активной сессии в Redis (выход, отзыв администратором, истёк TTL) — 401.
 * Вызов с timeout и ограниченным retry только при сетевой ошибке; если authservice так и не ответил — 503.
 */
@Component
public class SessionValidator {
    private static final Logger log = LoggerFactory.getLogger(SessionValidator.class);

    private final WebClient client;
    private final Duration timeout;
    private final int retries;

    public SessionValidator(@Value("${app.services.auth-url}") String authUrl,
                            @Value("${app.session-check.timeout-ms:2000}") long timeoutMs,
                            @Value("${app.session-check.retries:2}") int retries) {
        this.client = WebClient.builder().baseUrl(authUrl).build();
        this.timeout = Duration.ofMillis(timeoutMs);
        this.retries = retries;
    }

    /** Кто выполняет запрос: id пользователя, сессия, роль в системе, login. */
    public record SessionInfo(UUID userId, String sessionId, String role, String login) {
    }

    /** Результат: либо сессия, либо ошибка с HTTP-статусом и кодом для фронта. */
    public record Result(SessionInfo session, int status, String code, String message) {
        static Result ok(SessionInfo s) {
            return new Result(s, 200, null, null);
        }
    }

    public Mono<Result> validate(String token) {
        return client.post().uri("/internal/sessions/validate")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("token", token))
                .exchangeToMono(response -> {
                    HttpStatusCode status = response.statusCode();
                    if (status.is2xxSuccessful()) {
                        return response.bodyToMono(SessionInfo.class).map(Result::ok);
                    }
                    if (status.value() == 401) {
                        return response.bodyToMono(ErrorBody.class)
                                .defaultIfEmpty(new ErrorBody("SESSION_EXPIRED", "Сессия завершена, войдите снова"))
                                .map(e -> new Result(null, 401, e.error(), e.message()));
                    }
                    log.warn("authservice вернул {} при проверке сессии", status.value());
                    return Mono.just(unavailable());
                })
                .timeout(timeout)
                .retryWhen(Retry.backoff(retries, Duration.ofMillis(200))
                        .filter(e -> e instanceof WebClientRequestException)
                        .doBeforeRetry(s -> log.warn("Проверка сессии: повторная попытка {} ({})",
                                s.totalRetries() + 1, s.failure().getMessage())))
                .onErrorResume(e -> {
                    log.error("authservice недоступен, проверить сессию нельзя: {}", e.toString());
                    return Mono.just(unavailable());
                });
    }

    private static Result unavailable() {
        return new Result(null, 503, "SERVICE_UNAVAILABLE", "Сервис авторизации недоступен, попробуйте позже");
    }

    record ErrorBody(String error, String message) {
    }
}

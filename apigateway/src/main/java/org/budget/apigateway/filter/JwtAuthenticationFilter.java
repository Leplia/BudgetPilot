package org.budget.apigateway.filter;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.budget.apigateway.session.SessionValidator;
import org.budget.apigateway.session.SessionValidator.SessionInfo;
import org.budget.apigateway.util.JwtTokenProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Set;
import java.util.UUID;

/**
 * Защита REST API на входе (ЛР5):
 * 1) подпись, срок и тип JWT проверяются здесь же — мусор и просроченные токены не доходят до authservice;
 * 2) активная сессия проверяется в authservice (Redis): JWT без сессии — 401 SESSION_EXPIRED;
 * 3) /api/admin/** — только для роли ADMIN;
 * 4) пользователь передаётся сервисам заголовками X-User-Id, X-User-Login, X-User-Role, X-Session-Id.
 * Заголовки X-User-* и X-Session-Id от клиента всегда удаляются, чтобы их нельзя было подделать.
 */
@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {
    public static final String USER_ID_HEADER = "X-User-Id";
    public static final String USER_LOGIN_HEADER = "X-User-Login";
    public static final String USER_ROLE_HEADER = "X-User-Role";
    public static final String SESSION_HEADER = "X-Session-Id";
    public static final String REQUEST_ID_HEADER = "X-Request-Id";

    /** Публичные эндпоинты (API.md, раздел 11). */
    static final Set<String> PUBLIC_PATHS = Set.of(
            "/api/auth/register",
            "/api/auth/login",
            "/api/auth/refresh",
            "/api/auth/forgot-password",
            "/api/auth/reset-password",
            "/api/auth/verify-email");

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);
    private final JwtTokenProvider tokenProvider;
    private final SessionValidator sessionValidator;

    public JwtAuthenticationFilter(JwtTokenProvider tokenProvider, SessionValidator sessionValidator) {
        this.tokenProvider = tokenProvider;
        this.sessionValidator = sessionValidator;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getPath().value();

        if (path.startsWith("/internal")) {
            return GatewayErrors.write(exchange, HttpStatus.NOT_FOUND, "NOT_FOUND", "Не найдено");
        }

        if (request.getMethod() == HttpMethod.OPTIONS || isPublic(path)) {
            return chain.filter(withUser(exchange, null));
        }

        String token = extractBearer(request);
        if (token == null) {
            return GatewayErrors.write(exchange, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Требуется авторизация");
        }
        try {
            Claims claims = tokenProvider.verify(token).getPayload();
            if (!"access".equals(claims.get("type", String.class))) {
                return GatewayErrors.write(exchange, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Нужен access-токен");
            }
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("JWT отклонён для {}: {}", path, e.getMessage());
            return GatewayErrors.write(exchange, HttpStatus.UNAUTHORIZED, "TOKEN_EXPIRED",
                    "Сессия истекла, войдите снова");
        }
        return sessionValidator.validate(token).flatMap(result -> {
            if (result.session() == null) {
                return GatewayErrors.write(exchange, HttpStatus.valueOf(result.status()), result.code(),
                        result.message());
            }
            SessionInfo session = result.session();
            if (path.startsWith("/api/admin") && !"ADMIN".equals(session.role())) {
                log.info("Доступ к {} запрещён: пользователь {} с ролью {}", path, session.userId(), session.role());
                return GatewayErrors.write(exchange, HttpStatus.FORBIDDEN, "FORBIDDEN",
                        "Операция доступна только администратору");
            }
            return chain.filter(withUser(exchange, session));
        });
    }

    static boolean isPublic(String path) {
        String normalized = path.endsWith("/") && path.length() > 1 ? path.substring(0, path.length() - 1) : path;
        return PUBLIC_PATHS.contains(normalized);
    }

    private static ServerWebExchange withUser(ServerWebExchange exchange, SessionInfo session) {
        ServerHttpRequest mutated = exchange.getRequest().mutate()
                .headers(headers -> {
                    headers.remove(USER_ID_HEADER);
                    headers.remove(USER_LOGIN_HEADER);
                    headers.remove(USER_ROLE_HEADER);
                    headers.remove(SESSION_HEADER);
                    // Сквозной id запроса: по нему запрос прослеживается в логах всех сервисов, gRPC и Kafka
                    if (!headers.containsHeader(REQUEST_ID_HEADER)) {
                        headers.set(REQUEST_ID_HEADER, UUID.randomUUID().toString().substring(0, 8));
                    }
                    if (session != null) {
                        headers.set(USER_ID_HEADER, session.userId().toString());
                        headers.set(USER_ROLE_HEADER, session.role());
                        headers.set(SESSION_HEADER, session.sessionId());
                        if (session.login() != null) {
                            headers.set(USER_LOGIN_HEADER, session.login());
                        }
                    }
                })
                .build();
        return exchange.mutate().request(mutated).build();
    }

    private static String extractBearer(ServerHttpRequest request) {
        String header = request.getHeaders().getFirst("Authorization");
        if (header != null && header.startsWith("Bearer ") && header.length() > 7) {
            return header.substring(7).trim();
        }
        return null;
    }

    @Override
    public int getOrder() {
        return -100;
    }
}

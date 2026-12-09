package org.budget.apigateway.filter;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.time.Clock;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Защита от перебора паролей: не больше N запросов в минуту с одного IP
 * на /api/auth/login и /api/auth/forgot-password. Счётчики в памяти (одна копия gateway).
 */
@Component
public class RateLimitFilter implements GlobalFilter, Ordered {
    static final Set<String> LIMITED_PATHS = Set.of("/api/auth/login", "/api/auth/forgot-password");
    private static final int MAX_TRACKED_KEYS = 10_000;

    private final int limitPerMinute;
    private final Clock clock;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    @Autowired
    public RateLimitFilter(@Value("${app.rate-limit.requests-per-minute:10}") int limitPerMinute) {
        this(limitPerMinute, Clock.systemUTC());
    }

    RateLimitFilter(int limitPerMinute, Clock clock) {
        this.limitPerMinute = limitPerMinute;
        this.clock = clock;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getPath().value();
        if (request.getMethod() != HttpMethod.POST || !LIMITED_PATHS.contains(path)) {
            return chain.filter(exchange);
        }
        long minute = clock.millis() / 60_000;
        if (windows.size() > MAX_TRACKED_KEYS) {
            windows.values().removeIf(w -> w.minute < minute);
        }
        String key = clientIp(request) + ' ' + path;
        Window window = windows.compute(key, (k, w) -> w == null || w.minute != minute ? new Window(minute, 1)
                : new Window(minute, w.count + 1));
        if (window.count > limitPerMinute) {
            exchange.getResponse().getHeaders().set("Retry-After", "60");
            return GatewayErrors.write(exchange, HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_REQUESTS",
                    "Слишком много попыток, подождите минуту");
        }
        return chain.filter(exchange);
    }

    private static String clientIp(ServerHttpRequest request) {
        String forwarded = request.getHeaders().getFirst("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        InetSocketAddress remote = request.getRemoteAddress();
        return remote == null || remote.getAddress() == null ? "unknown" : remote.getAddress().getHostAddress();
    }

    @Override
    public int getOrder() {
        return -200;
    }

    private record Window(long minute, int count) {
    }
}

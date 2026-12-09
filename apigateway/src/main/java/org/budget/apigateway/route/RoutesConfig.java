package org.budget.apigateway.route;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Маршрутизация (API.md, раздел 11). Снаружи пути /api/..., внутри сервисов — /api/v1/...
 * Публикуются только перечисленные пути: /internal/** и старые служебные эндпоинты authservice
 * (/auth/update, /users/{id}) снаружи недоступны.
 */
@Configuration
public class RoutesConfig {
    private static final String API_REGEX = "/api/(?<segment>.*)";
    private static final String API_V1 = "/api/v1/${segment}";

    @Bean
    public RouteLocator routes(RouteLocatorBuilder builder,
                               @Value("${app.services.auth-url}") String authUrl,
                               @Value("${app.services.group-url}") String groupUrl,
                               @Value("${app.services.transaction-url}") String transactionUrl) {
        return builder.routes()
                // Операции, планы, статистика и запросы группы живут в transactionservice — проверяется раньше /api/groups/**
                .route("transactionservice", r -> r.order(0)
                        .path("/api/groups/*/transactions/**", "/api/groups/*/stats/**",
                                "/api/groups/*/requests/**", "/api/groups/*/plans/**", "/api/transactions/**",
                                "/api/requests/**", "/api/plans/**", "/api/stats/**", "/api/categories/**")
                        .filters(f -> f.rewritePath(API_REGEX, API_V1))
                        .uri(transactionUrl))
                .route("groupservice", r -> r.order(1)
                        .path("/api/groups/**")
                        .filters(f -> f.rewritePath(API_REGEX, API_V1))
                        .uri(groupUrl))
                .route("authservice", r -> r.order(2)
                        .path("/api/auth/register", "/api/auth/login", "/api/auth/refresh", "/api/auth/logout",
                                "/api/auth/forgot-password", "/api/auth/reset-password", "/api/auth/verify-email",
                                "/api/users/me/**", "/api/admin/**")
                        .filters(f -> f.rewritePath(API_REGEX, API_V1))
                        .uri(authUrl))
                .build();
    }
}

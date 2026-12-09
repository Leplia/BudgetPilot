package org.budget.apigateway;

import org.budget.apigateway.util.JwtTokenProvider;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import reactor.core.publisher.Mono;
import reactor.netty.DisposableServer;
import reactor.netty.http.server.HttpServer;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Gateway целиком: настоящие маршруты и фильтры, вместо сервисов — три маленьких HTTP-сервера,
 * которые запоминают, какой запрос к ним пришёл. «authservice» ещё и проверяет сессии:
 * активны только сессии токенов, выданных через {@link #access()} и {@link #admin()}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "jwt.secret=gateway-test-secret-key-0123456789abcdef",
        "app.rate-limit.requests-per-minute=3"})
class GatewayRoutingTest {

    /** Последний запрос, который получил сервис: "GET /api/v1/... | X-User-Id". */
    private static final Map<String, String> lastRequest = new ConcurrentHashMap<>();
    private static final Map<String, DisposableServer> backends = new ConcurrentHashMap<>();
    /** Активные сессии: токен → ответ /internal/sessions/validate. */
    private static final Map<String, String> activeSessions = new ConcurrentHashMap<>();
    /** Заголовки X-User-Role и X-Session-Id последнего запроса к сервису. */
    private static final Map<String, String> lastIdentity = new ConcurrentHashMap<>();
    private static final Pattern TOKEN = Pattern.compile("\"token\"\\s*:\\s*\"([^\"]+)\"");

    @Autowired
    private JwtTokenProvider jwtTokenProvider;
    @Autowired
    private Environment environment;

    private final UUID userId = UUID.randomUUID();

    @DynamicPropertySource
    static void backendUrls(DynamicPropertyRegistry registry) {
        registry.add("app.services.auth-url", () -> start("auth"));
        registry.add("app.services.group-url", () -> start("group"));
        registry.add("app.services.transaction-url", () -> start("transaction"));
    }

    private static String start(String name) {
        DisposableServer server = backends.computeIfAbsent(name, n -> HttpServer.create()
                .host("127.0.0.1")
                .port(0)
                .handle((request, response) -> {
                    if (request.uri().equals("/internal/sessions/validate")) {
                        return request.receive().aggregate().asString().defaultIfEmpty("").flatMap(body -> {
                            Matcher m = TOKEN.matcher(body);
                            String session = m.find() ? activeSessions.get(m.group(1)) : null;
                            return session != null
                                    ? response.header("Content-Type", "application/json")
                                            .sendString(Mono.just(session)).then()
                                    : response.status(401).header("Content-Type", "application/json")
                                            .sendString(Mono.just("{\"error\":\"SESSION_EXPIRED\","
                                                    + "\"message\":\"Сессия завершена, войдите снова\"}")).then();
                        });
                    }
                    lastRequest.put(n, request.method().name() + " " + request.uri()
                            + " | " + request.requestHeaders().get("X-User-Id"));
                    lastIdentity.put(n, request.requestHeaders().get("X-User-Role") + " "
                            + request.requestHeaders().get("X-Session-Id") + " "
                            + (request.requestHeaders().get("X-Request-Id") != null));
                    return response.header("Content-Type", "application/json")
                            .sendString(Mono.just("{\"service\":\"" + n + "\"}"));
                })
                .bindNow());
        return "http://127.0.0.1:" + server.port();
    }

    @AfterAll
    static void stopBackends() {
        backends.values().forEach(DisposableServer::disposeNow);
    }

    @BeforeEach
    void clear() {
        lastRequest.clear();
        lastIdentity.clear();
    }

    /** Ответ gateway: статус, заголовки и тело. */
    private record Res(int statusCode, org.springframework.http.HttpHeaders headers, String body) {
    }

    private Res send(String method, String path, String token, Map<String, String> headers) {
        WebClient client = WebClient.create("http://127.0.0.1:" + environment.getProperty("local.server.port"));
        WebClient.RequestBodySpec spec = client.method(HttpMethod.valueOf(method))
                .uri(path)
                .headers(h -> {
                    if (token != null) {
                        h.setBearerAuth(token);
                    }
                    headers.forEach(h::set);
                });
        if (method.equals("POST")) {
            spec.contentType(MediaType.APPLICATION_JSON).bodyValue("{}");
        }
        ResponseEntity<String> entity = spec.exchangeToMono(r -> r.toEntity(String.class)).block();
        return new Res(entity.getStatusCode().value(), entity.getHeaders(),
                entity.getBody() == null ? "" : entity.getBody());
    }

    /** Access-токен с активной сессией обычного пользователя. */
    private String access() {
        return withSession(jwtTokenProvider.generateAccessToken(userId, "john"), "USER");
    }

    private String admin() {
        return withSession(jwtTokenProvider.generateAccessToken(userId, "admin"), "ADMIN");
    }

    private String withSession(String token, String role) {
        activeSessions.put(token, """
                {"userId":"%s","sessionId":"sid-%s","role":"%s","login":"john"}""".formatted(userId, role, role));
        return token;
    }

    @Test
    @DisplayName("Операции группы уходят в transactionservice с /api/v1 и X-User-Id из токена")
    void groupTransactions_routedToTransactionService() throws Exception {
        Res res = send("GET", "/api/groups/g1/transactions?page=2&size=10", access(), Map.of());

        assertThat(res.statusCode()).isEqualTo(200);
        assertThat(lastRequest.get("transaction"))
                .isEqualTo("GET /api/v1/groups/g1/transactions?page=2&size=10 | " + userId);
        assertThat(lastRequest).doesNotContainKey("group");
    }

    @Test
    @DisplayName("Статистика, запросы, планы и категории — transactionservice; группа и цели — groupservice")
    void routing() throws Exception {
        send("GET", "/api/groups/g1/stats/summary?month=2026-10", access(), Map.of());
        assertThat(lastRequest.get("transaction")).startsWith("GET /api/v1/groups/g1/stats/summary");
        send("POST", "/api/groups/g1/requests", access(), Map.of());
        assertThat(lastRequest.get("transaction")).startsWith("POST /api/v1/groups/g1/requests |");
        send("GET", "/api/categories", access(), Map.of());
        assertThat(lastRequest.get("transaction")).startsWith("GET /api/v1/categories |");
        send("POST", "/api/requests/r1/approve", access(), Map.of());
        assertThat(lastRequest.get("transaction")).startsWith("POST /api/v1/requests/r1/approve |");
        send("GET", "/api/groups/g1/plans", access(), Map.of());
        assertThat(lastRequest.get("transaction")).startsWith("GET /api/v1/groups/g1/plans |");
        send("POST", "/api/plans/p1/complete", access(), Map.of());
        assertThat(lastRequest.get("transaction")).startsWith("POST /api/v1/plans/p1/complete |");

        send("GET", "/api/groups/g1", access(), Map.of());
        assertThat(lastRequest.get("group")).isEqualTo("GET /api/v1/groups/g1 | " + userId);
        send("PUT", "/api/groups/g1/budgets", access(), Map.of());
        assertThat(lastRequest.get("group")).startsWith("PUT /api/v1/groups/g1/budgets |");
        send("POST", "/api/groups/g1/goals", access(), Map.of());
        assertThat(lastRequest.get("group")).startsWith("POST /api/v1/groups/g1/goals |");

        send("GET", "/api/users/me", access(), Map.of());
        assertThat(lastRequest.get("auth")).isEqualTo("GET /api/v1/users/me | " + userId);
    }

    @Test
    @DisplayName("Публичный вход без токена; поддельный X-User-Id от клиента удаляется")
    void publicEndpoint_stripsSpoofedHeader() throws Exception {
        Res res = send("POST", "/api/auth/register", null,
                Map.of("X-User-Id", UUID.randomUUID().toString()));

        assertThat(res.statusCode()).isEqualTo(200);
        assertThat(lastRequest.get("auth")).isEqualTo("POST /api/v1/auth/register | null");
    }

    @Test
    @DisplayName("Без токена, с мусором или с refresh-токеном вместо access → 401, сервис не вызывается")
    void protectedEndpoint_requiresAccessToken() throws Exception {
        assertThat(send("GET", "/api/groups", null, Map.of()).statusCode()).isEqualTo(401);
        assertThat(send("GET", "/api/groups", "garbage", Map.of()).statusCode()).isEqualTo(401);
        Res refresh = send("GET", "/api/groups", jwtTokenProvider.generateRefreshToken(userId), Map.of());
        assertThat(refresh.statusCode()).isEqualTo(401);
        assertThat(refresh.body()).contains("\"message\"");
        assertThat(lastRequest).isEmpty();
    }

    @Test
    @DisplayName("Валидный JWT без активной сессии (выход, отзыв, TTL) → 401 SESSION_EXPIRED, сервис не вызывается")
    void validJwtWithoutSession_rejected() throws Exception {
        String token = jwtTokenProvider.generateAccessToken(userId, "john"); // подпись верна, сессии нет

        Res res = send("GET", "/api/groups", token, Map.of());

        assertThat(res.statusCode()).isEqualTo(401);
        assertThat(res.body()).contains("SESSION_EXPIRED");
        assertThat(lastRequest).isEmpty();
    }

    @Test
    @DisplayName("Сервисам передаются роль, сессия и requestId; подделанные клиентом X-User-Role/X-Session-Id удаляются")
    void identityHeaders() throws Exception {
        send("GET", "/api/groups", access(), Map.of("X-User-Role", "ADMIN", "X-Session-Id", "forged"));

        assertThat(lastIdentity.get("group")).isEqualTo("USER sid-USER true");
    }

    @Test
    @DisplayName("/api/admin/**: пользователю 403, администратору — маршрут в authservice /api/v1/admin")
    void adminRoutes() throws Exception {
        Res forbidden = send("GET", "/api/admin/users", access(), Map.of());
        assertThat(forbidden.statusCode()).isEqualTo(403);
        assertThat(lastRequest).isEmpty();

        Res ok = send("GET", "/api/admin/users", admin(), Map.of());
        assertThat(ok.statusCode()).isEqualTo(200);
        assertThat(lastRequest.get("auth")).isEqualTo("GET /api/v1/admin/users | " + userId);
        assertThat(lastIdentity.get("auth")).startsWith("ADMIN ");
    }

    @Test
    @DisplayName("/internal/** и служебные эндпоинты authservice снаружи недоступны")
    void internalAndLegacyNotPublished() throws Exception {
        assertThat(send("GET", "/internal/users?ids=1", access(), Map.of()).statusCode()).isEqualTo(404);
        assertThat(send("DELETE", "/api/users/" + UUID.randomUUID(), access(), Map.of()).statusCode()).isEqualTo(404);
        assertThat(send("PUT", "/api/auth/update", access(), Map.of()).statusCode()).isEqualTo(404);
        assertThat(lastRequest).isEmpty();
    }

    @Test
    @DisplayName("CORS: preflight с dev-сервера фронта разрешён")
    void corsPreflight() throws Exception {
        Res res = send("OPTIONS", "/api/groups", null, Map.of(
                "Origin", "http://localhost:5173",
                "Access-Control-Request-Method", "POST",
                "Access-Control-Request-Headers", "authorization,content-type"));

        assertThat(res.statusCode()).isEqualTo(200);
        assertThat(res.headers().getFirst("Access-Control-Allow-Origin")).isEqualTo("http://localhost:5173");
    }

    @Test
    @DisplayName("Rate limit на /api/auth/forgot-password: после лимита → 429")
    void rateLimit() throws Exception {
        Map<String, String> ip = Map.of("X-Forwarded-For", "203.0.113." + (int) (Math.random() * 200));
        for (int i = 0; i < 3; i++) {
            assertThat(send("POST", "/api/auth/forgot-password", null, ip).statusCode()).isEqualTo(200);
        }
        Res blocked = send("POST", "/api/auth/forgot-password", null, ip);
        assertThat(blocked.statusCode()).isEqualTo(429);
        assertThat(blocked.headers().getFirst("Retry-After")).isEqualTo("60");
    }
}

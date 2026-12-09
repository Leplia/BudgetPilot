package org.budget.commonaudit.grpc;

import io.grpc.Grpc;
import io.grpc.InsecureChannelCredentials;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.inprocess.InProcessChannelBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Канал к другому сервису с политикой надёжности:
 * - timeout (deadline) на каждый вызов — см. {@link #timeoutMs()}; клиент ставит его через
 *   stub.withDeadlineAfter(...). Deadline ограничивает вызов целиком, вместе с повторами;
 * - retry только для временной ошибки UNAVAILABLE, не больше maxAttempts попыток, с экспоненциальной паузой
 *   0,2 с → 0,4 с → … (не больше 2 с). DEADLINE_EXCEEDED не повторяется: время на операцию уже вышло.
 * Канал создаётся при первом вызове, поэтому сервис стартует, даже если соседний сервис ещё не поднят.
 */
public class GrpcChannel implements DisposableBean {
    private static final Logger log = LoggerFactory.getLogger(GrpcChannel.class);
    public static final String IN_PROCESS = "in-process:";

    private final String target;
    private final String serviceName;
    private final long timeoutMs;
    private final int maxAttempts;
    private volatile ManagedChannel channel;

    /**
     * @param target      адрес, например groupservice:9091
     * @param serviceName полное имя gRPC-сервиса из .proto, например budget.group.v1.GroupService
     */
    public GrpcChannel(String target, String serviceName, long timeoutMs, int maxAttempts) {
        this.target = target;
        this.serviceName = serviceName;
        this.timeoutMs = timeoutMs;
        this.maxAttempts = maxAttempts;
    }

    public ManagedChannel get() {
        ManagedChannel current = channel;
        if (current == null) {
            synchronized (this) {
                if (channel == null) {
                    channel = build();
                    log.info("gRPC-канал к {} ({}): timeout {} мс, попыток {}", serviceName, target, timeoutMs,
                            maxAttempts);
                }
                current = channel;
            }
        }
        return current;
    }

    public long timeoutMs() {
        return timeoutMs;
    }

    private ManagedChannel build() {
        Map<String, Object> retryPolicy = Map.of(
                "maxAttempts", (double) maxAttempts,
                "initialBackoff", "0.2s",
                "maxBackoff", "2s",
                "backoffMultiplier", 2.0,
                "retryableStatusCodes", List.of("UNAVAILABLE"));
        Map<String, Object> methodConfig = Map.of(
                "name", List.of(Map.of("service", serviceName)),
                "retryPolicy", retryPolicy);
        // in-process:<имя> — канал внутри JVM для тестов (та же политика повторов и таймаутов)
        ManagedChannelBuilder<?> builder = target.startsWith(IN_PROCESS)
                ? InProcessChannelBuilder.forName(target.substring(IN_PROCESS.length()))
                : Grpc.newChannelBuilder(target, InsecureChannelCredentials.create());
        return builder
                .defaultServiceConfig(Map.of("methodConfig", List.of(methodConfig)))
                .enableRetry()
                .maxRetryAttempts(maxAttempts)
                .intercept(new GrpcClientInterceptor(this::resetAfterFailure))
                .build();
    }

    /**
     * Сосед недоступен (UNAVAILABLE или timeout): канал переводится в idle, чтобы следующий вызов заново определил адрес сервиса
     * и подключился сразу после его перезапуска, не дожидаясь паузы между попытками DNS (до минуты и больше).
     */
    private void resetAfterFailure() {
        ManagedChannel current = channel;
        if (current != null) {
            log.info("gRPC-канал к {} сброшен после сбоя: следующий вызов подключится заново", serviceName);
            current.enterIdle();
        }
    }

    @Override
    public void destroy() throws InterruptedException {
        ManagedChannel current = channel;
        if (current != null) {
            current.shutdown().awaitTermination(3, TimeUnit.SECONDS);
        }
    }
}

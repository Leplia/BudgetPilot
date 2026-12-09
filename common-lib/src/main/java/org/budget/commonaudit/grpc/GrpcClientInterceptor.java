package org.budget.commonaudit.grpc;

import io.grpc.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

/**
 * Клиентский интерцептор: передаёт requestId в метаданных, логирует вызов, повторные попытки,
 * итоговый статус и время. Повторы выполняет сам gRPC по retryPolicy канала (см. GrpcChannels).
 */
public class GrpcClientInterceptor implements ClientInterceptor {
    private static final Logger log = LoggerFactory.getLogger(GrpcClientInterceptor.class);

    /** Вызывается, когда вызов не удался из-за недоступности соседа: UNAVAILABLE после всех попыток или timeout. */
    private final Runnable onUnavailable;

    public GrpcClientInterceptor() {
        this(() -> {
        });
    }

    public GrpcClientInterceptor(Runnable onUnavailable) {
        this.onUnavailable = onUnavailable;
    }

    @Override
    public <Q, R> ClientCall<Q, R> interceptCall(MethodDescriptor<Q, R> method, CallOptions options, Channel next) {
        String requestId = RequestIds.currentOrNew();
        String name = method.getFullMethodName();
        long started = System.nanoTime();

        CallOptions withRetryLog = options.withStreamTracerFactory(new ClientStreamTracer.Factory() {
            @Override
            public ClientStreamTracer newClientStreamTracer(ClientStreamTracer.StreamInfo info, Metadata headers) {
                if (info.getPreviousAttempts() > 0) {
                    withMdc(requestId, () -> log.warn("gRPC -> {} повторная попытка {}", name,
                            info.getPreviousAttempts() + 1));
                }
                return new ClientStreamTracer() {
                };
            }
        });

        return new ForwardingClientCall.SimpleForwardingClientCall<>(next.newCall(method, withRetryLog)) {
            @Override
            public void start(Listener<R> listener, Metadata headers) {
                headers.put(RequestIds.GRPC_HEADER, requestId);
                super.start(new ForwardingClientCallListener.SimpleForwardingClientCallListener<>(listener) {
                    @Override
                    public void onClose(Status status, Metadata trailers) {
                        long ms = (System.nanoTime() - started) / 1_000_000;
                        withMdc(requestId, () -> {
                            if (status.isOk()) {
                                log.info("gRPC -> {} OK за {} мс", name, ms);
                            } else {
                                log.warn("gRPC -> {} {} за {} мс: {}", name, status.getCode(), ms,
                                        status.getDescription());
                            }
                        });
                        if (status.getCode() == Status.Code.UNAVAILABLE
                                || status.getCode() == Status.Code.DEADLINE_EXCEEDED) {
                            onUnavailable.run();
                        }
                        super.onClose(status, trailers);
                    }
                }, headers);
            }
        };
    }

    private static void withMdc(String requestId, Runnable action) {
        String previous = MDC.get(RequestIds.MDC_KEY);
        MDC.put(RequestIds.MDC_KEY, requestId);
        try {
            action.run();
        } finally {
            if (previous == null) {
                MDC.remove(RequestIds.MDC_KEY);
            } else {
                MDC.put(RequestIds.MDC_KEY, previous);
            }
        }
    }
}

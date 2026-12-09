package org.budget.commonaudit.grpc;

import io.grpc.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Серверный интерцептор: requestId из метаданных в MDC, лог каждого вызова со статусом и временем,
 * перевод исключений сервисного слоя в статус gRPC (сервер не падает, клиент получает понятную ошибку).
 */
public class GrpcServerInterceptor implements ServerInterceptor {
    private static final Logger log = LoggerFactory.getLogger(GrpcServerInterceptor.class);

    @Override
    public <Q, R> ServerCall.Listener<Q> interceptCall(ServerCall<Q, R> call, Metadata headers,
                                                       ServerCallHandler<Q, R> next) {
        String incoming = headers.get(RequestIds.GRPC_HEADER);
        String requestId = incoming != null ? incoming : RequestIds.newId();
        String method = call.getMethodDescriptor().getFullMethodName();
        long started = System.nanoTime();
        AtomicBoolean closed = new AtomicBoolean();

        ServerCall<Q, R> tracked = new ForwardingServerCall.SimpleForwardingServerCall<>(call) {
            @Override
            public void close(Status status, Metadata trailers) {
                if (!closed.compareAndSet(false, true)) {
                    return;
                }
                long ms = (System.nanoTime() - started) / 1_000_000;
                withMdc(requestId, () -> {
                    if (status.isOk()) {
                        log.info("gRPC <- {} OK за {} мс", method, ms);
                    } else {
                        log.warn("gRPC <- {} {} за {} мс: {}", method, status.getCode(), ms, status.getDescription());
                    }
                });
                super.close(status, trailers);
            }
        };

        ServerCall.Listener<Q> delegate;
        MDC.put(RequestIds.MDC_KEY, requestId);
        try {
            delegate = next.startCall(tracked, headers);
        } finally {
            MDC.remove(RequestIds.MDC_KEY);
        }

        return new ForwardingServerCallListener.SimpleForwardingServerCallListener<>(delegate) {
            @Override
            public void onMessage(Q message) {
                guarded(() -> super.onMessage(message));
            }

            @Override
            public void onHalfClose() {
                guarded(super::onHalfClose);
            }

            @Override
            public void onComplete() {
                withMdc(requestId, super::onComplete);
            }

            @Override
            public void onCancel() {
                withMdc(requestId, super::onCancel);
            }

            private void guarded(Runnable action) {
                MDC.put(RequestIds.MDC_KEY, requestId);
                try {
                    action.run();
                } catch (RuntimeException e) {
                    Status status = GrpcErrors.toStatus(e);
                    if (status.getCode() == Status.Code.INTERNAL) {
                        log.error("gRPC <- {}: необработанная ошибка", method, e);
                    }
                    tracked.close(status, GrpcErrors.trailers(e));
                } finally {
                    MDC.remove(RequestIds.MDC_KEY);
                }
            }
        };
    }

    private static void withMdc(String requestId, Runnable action) {
        MDC.put(RequestIds.MDC_KEY, requestId);
        try {
            action.run();
        } finally {
            MDC.remove(RequestIds.MDC_KEY);
        }
    }
}

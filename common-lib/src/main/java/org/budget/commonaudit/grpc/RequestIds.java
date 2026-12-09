package org.budget.commonaudit.grpc;

import io.grpc.Metadata;
import org.slf4j.MDC;

import java.util.UUID;

/**
 * Сквозной идентификатор запроса: создаётся на входе (gateway), передаётся по gRPC в метаданных
 * и в заголовке Kafka-сообщения и попадает в каждую строку лога (MDC). По нему видно весь путь операции.
 */
public final class RequestIds {
    public static final String MDC_KEY = "requestId";
    public static final String HEADER_NAME = "x-request-id";
    public static final Metadata.Key<String> GRPC_HEADER =
            Metadata.Key.of(HEADER_NAME, Metadata.ASCII_STRING_MARSHALLER);

    private RequestIds() {
    }

    /** Текущий id из MDC; если его нет — новый. */
    public static String currentOrNew() {
        String id = MDC.get(MDC_KEY);
        return id != null ? id : newId();
    }

    public static String newId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}

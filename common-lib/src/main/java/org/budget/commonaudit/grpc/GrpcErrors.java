package org.budget.commonaudit.grpc;

import io.grpc.Metadata;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.budget.commonaudit.error.BusinessException;

/**
 * Перевод ошибок между слоями. На сервере BusinessException становится статусом gRPC
 * (код ошибки передаётся в trailer x-error-code), на клиенте статус снова становится BusinessException.
 */
public final class GrpcErrors {
    public static final Metadata.Key<String> ERROR_CODE =
            Metadata.Key.of("x-error-code", Metadata.ASCII_STRING_MARSHALLER);

    private GrpcErrors() {
    }

    public static Status toStatus(Throwable e) {
        if (e instanceof StatusRuntimeException sre) {
            return sre.getStatus();
        }
        if (e instanceof BusinessException be) {
            Status status = switch (be.httpStatus()) {
                case 400 -> Status.INVALID_ARGUMENT;
                case 401 -> Status.UNAUTHENTICATED;
                case 403 -> Status.PERMISSION_DENIED;
                case 404 -> Status.NOT_FOUND;
                case 409 -> Status.FAILED_PRECONDITION;
                case 503 -> Status.UNAVAILABLE;
                default -> Status.INTERNAL;
            };
            return status.withDescription(be.getMessage());
        }
        if (e instanceof IllegalArgumentException) {
            return Status.INVALID_ARGUMENT.withDescription("Некорректный идентификатор или параметр");
        }
        return Status.INTERNAL.withDescription("Внутренняя ошибка сервиса");
    }

    public static Metadata trailers(Throwable e) {
        Metadata trailers = new Metadata();
        if (e instanceof BusinessException be) {
            trailers.put(ERROR_CODE, be.code());
        }
        return trailers;
    }

    public static boolean isNotFound(StatusRuntimeException e) {
        return e.getStatus().getCode() == Status.Code.NOT_FOUND;
    }

    /** Ошибка gRPC-вызова другого сервиса → бизнес-ошибка с понятным текстом. */
    public static BusinessException toBusiness(StatusRuntimeException e, String serviceTitle) {
        Status status = e.getStatus();
        String code = e.getTrailers() == null ? null : e.getTrailers().get(ERROR_CODE);
        return switch (status.getCode()) {
            case UNAVAILABLE, DEADLINE_EXCEEDED, CANCELLED -> new BusinessException(503, "SERVICE_UNAVAILABLE",
                    "Сервис " + serviceTitle + " недоступен, попробуйте позже");
            case INVALID_ARGUMENT -> new BusinessException(400, orDefault(code, "VALIDATION_ERROR"), status.getDescription());
            case UNAUTHENTICATED -> new BusinessException(401, orDefault(code, "UNAUTHORIZED"), status.getDescription());
            case PERMISSION_DENIED -> new BusinessException(403, orDefault(code, "FORBIDDEN"), status.getDescription());
            case NOT_FOUND -> new BusinessException(404, orDefault(code, "NOT_FOUND"), status.getDescription());
            case FAILED_PRECONDITION, ALREADY_EXISTS -> new BusinessException(409, orDefault(code, "CONFLICT"),
                    status.getDescription());
            default -> new BusinessException(502, "UPSTREAM_ERROR", "Ошибка сервиса " + serviceTitle);
        };
    }

    private static String orDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}

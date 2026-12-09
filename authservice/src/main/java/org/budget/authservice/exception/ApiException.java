package org.budget.authservice.exception;

import org.budget.commonaudit.error.BusinessException;
import org.springframework.http.HttpStatus;

/** Ошибка бизнес-логики authservice: HTTP-статус, машинный код для фронта и текст для пользователя. */
public class ApiException extends BusinessException {

    public ApiException(HttpStatus status, String code, String message) {
        super(status.value(), code, message);
    }

    public HttpStatus getStatus() {
        return HttpStatus.valueOf(httpStatus());
    }

    public String getCode() {
        return code();
    }

    public static ApiException notFound(String code, String message) {
        return new ApiException(HttpStatus.NOT_FOUND, code, message);
    }

    public static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }

    public static ApiException badRequest(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }

    public static ApiException forbidden(String message) {
        return new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", message);
    }

    public static ApiException unauthorized(String code, String message) {
        return new ApiException(HttpStatus.UNAUTHORIZED, code, message);
    }
}

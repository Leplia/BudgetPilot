package org.budget.commonaudit.error;

/**
 * Ошибка бизнес-логики: HTTP-статус, машинный код для клиента и текст для пользователя.
 * От неё наследуются ApiException сервисов; по ней же gRPC-интерцептор выбирает статус ответа.
 */
public class BusinessException extends RuntimeException {
    private final int httpStatus;
    private final String code;

    public BusinessException(int httpStatus, String code, String message) {
        super(message);
        this.httpStatus = httpStatus;
        this.code = code;
    }

    public int httpStatus() {
        return httpStatus;
    }

    public String code() {
        return code;
    }
}

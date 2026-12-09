package org.budget.commonaudit.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Тело ошибки: { "error": "...", "code": "...", "message": "..." }.
 * code дублирует error — так поле называется в API.md; фронт показывает message.
 */
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class ErrorResponse {
    private String error;
    private String message;

    public String getCode() {
        return error;
    }
}

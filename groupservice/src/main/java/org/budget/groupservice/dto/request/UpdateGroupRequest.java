package org.budget.groupservice.dto.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Частичное обновление: поле со значением null не меняется. */
public record UpdateGroupRequest(
        @Pattern(regexp = ".*\\S.*", message = "Название не может быть пустым")
        @Size(max = 100, message = "Название не длиннее 100 символов")
        String name,

        @Size(max = 500, message = "Описание не длиннее 500 символов")
        String description,

        @Size(max = 32, message = "Слишком длинная иконка")
        String icon,

        @Pattern(regexp = "^[A-Z]{3}$", message = "Валюта должна быть кодом ISO 4217, например RUB")
        String currency,

        Boolean hasIncome
) {
}

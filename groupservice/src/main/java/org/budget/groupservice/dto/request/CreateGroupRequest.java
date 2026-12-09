package org.budget.groupservice.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateGroupRequest(
        @NotBlank(message = "Укажите название группы")
        @Size(max = 100, message = "Название не длиннее 100 символов")
        String name,

        @Size(max = 500, message = "Описание не длиннее 500 символов")
        String description,

        @Size(max = 32, message = "Слишком длинная иконка")
        String icon,

        @NotBlank(message = "Укажите валюту группы")
        @Pattern(regexp = "^[A-Z]{3}$", message = "Валюта должна быть кодом ISO 4217, например RUB")
        String currency,

        /** Есть ли у группы доходы; null — есть. Без доходов группа считает только траты. */
        Boolean hasIncome
) {
}

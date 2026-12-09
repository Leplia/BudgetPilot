package org.budget.transactionservice.dto.request;

import jakarta.validation.constraints.*;
import org.budget.transactionservice.model.PlanRepeat;
import org.budget.transactionservice.model.RequestPriority;
import org.budget.transactionservice.model.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Тела входящих запросов transactionservice. */
public final class Requests {
    private Requests() {
    }

    /** POST /groups/{groupId}/transactions. date не обязательна: по умолчанию текущий момент. */
    public record CreateTransactionRequest(
            @NotNull(message = "Укажите тип операции: income или expense")
            TransactionType type,

            @NotNull(message = "Укажите сумму")
            @DecimalMin(value = "0.01", message = "Сумма должна быть больше нуля")
            @Digits(integer = 12, fraction = 2, message = "Сумма: не больше 12 цифр и 2 знаков после запятой")
            BigDecimal amount,

            @NotBlank(message = "Укажите категорию")
            String categoryId,

            @Size(max = 500, message = "Описание не длиннее 500 символов")
            String description,

            Instant date
    ) {
    }

    /** POST /groups/{groupId}/plans. repeat по умолчанию none (разовый). */
    public record CreatePlanRequest(
            @NotBlank(message = "Укажите название")
            @Size(max = 200, message = "Название не длиннее 200 символов")
            String title,

            @NotNull(message = "Укажите тип: income или expense")
            TransactionType type,

            @NotNull(message = "Укажите сумму")
            @DecimalMin(value = "0.01", message = "Сумма должна быть больше нуля")
            @Digits(integer = 12, fraction = 2, message = "Сумма: не больше 12 цифр и 2 знаков после запятой")
            BigDecimal amount,

            @NotBlank(message = "Укажите категорию")
            String categoryId,

            @NotNull(message = "Укажите дату")
            LocalDate date,

            PlanRepeat repeat
    ) {
    }

    /** PATCH /plans/{id}: null не меняет поле. Новая дата задаёт и день месяца для ежемесячного плана. */
    public record UpdatePlanRequest(
            @Size(max = 200, message = "Название не длиннее 200 символов") String title,
            @DecimalMin(value = "0.01", message = "Сумма должна быть больше нуля")
            @Digits(integer = 12, fraction = 2, message = "Сумма: не больше 12 цифр и 2 знаков после запятой")
            BigDecimal amount,
            String categoryId,
            LocalDate date,
            PlanRepeat repeat,
            Boolean active
    ) {
    }

    /** POST /plans/{id}/complete: записать операцию по плану. Сумма по умолчанию — из плана, дата — сейчас. */
    public record CompletePlanRequest(
            @DecimalMin(value = "0.01", message = "Сумма должна быть больше нуля")
            @Digits(integer = 12, fraction = 2, message = "Сумма: не больше 12 цифр и 2 знаков после запятой")
            BigDecimal amount,
            Instant date
    ) {
    }

    /** POST /groups/{groupId}/requests. priority по умолчанию medium. */
    public record CreatePurchaseRequest(
            @NotBlank(message = "Укажите, что нужно купить")
            @Size(max = 200, message = "Название не длиннее 200 символов")
            String title,

            @NotNull(message = "Укажите сумму")
            @DecimalMin(value = "0.01", message = "Сумма должна быть больше нуля")
            @Digits(integer = 12, fraction = 2, message = "Сумма: не больше 12 цифр и 2 знаков после запятой")
            BigDecimal amount,

            @NotBlank(message = "Укажите категорию")
            String categoryId,

            @Size(max = 1000, message = "Комментарий не длиннее 1000 символов")
            String comment,

            @Size(max = 1000, message = "Ссылка не длиннее 1000 символов")
            @Pattern(regexp = "^https?://\\S+$", message = "Ссылка должна начинаться с http:// или https://")
            String link,

            RequestPriority priority
    ) {
    }

    /** POST /requests/{id}/approve и /reject */
    public record ReviewRequest(
            @Size(max = 1000, message = "Комментарий не длиннее 1000 символов")
            String comment
    ) {
    }
}

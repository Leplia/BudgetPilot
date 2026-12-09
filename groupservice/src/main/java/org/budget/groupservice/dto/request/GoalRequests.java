package org.budget.groupservice.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Запросы для целей накоплений и общего бюджета группы. */
public final class GoalRequests {
    private GoalRequests() {
    }

    public record CreateGoalRequest(
            @NotBlank(message = "Укажите, на что копите")
            @Size(max = 100, message = "Название не длиннее 100 символов") String title,
            @Size(max = 32, message = "Слишком длинная иконка") String icon,
            @NotNull(message = "Укажите сумму цели")
            @DecimalMin(value = "0.01", message = "Сумма цели должна быть больше нуля") BigDecimal targetAmount,
            LocalDate deadline) {
    }

    /** Частичное обновление: null не меняет поле. */
    public record UpdateGoalRequest(
            @Size(max = 100, message = "Название не длиннее 100 символов") String title,
            @Size(max = 32, message = "Слишком длинная иконка") String icon,
            @DecimalMin(value = "0.01", message = "Сумма цели должна быть больше нуля") BigDecimal targetAmount,
            LocalDate deadline,
            /** true — убрать срок */
            Boolean clearDeadline) {
    }

    /** Положить (amount > 0) или забрать (amount < 0) деньги из копилки цели. */
    public record DepositRequest(@NotNull(message = "Укажите сумму") BigDecimal amount) {
    }

    /** Общий бюджет на месяц; null — убрать. */
    public record MonthlyBudgetRequest(@DecimalMin(value = "0", message = "Бюджет не может быть отрицательным") BigDecimal amount) {
    }
}

package org.budget.transactionservice.service;

import org.budget.transactionservice.exception.ApiException;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;

/** Месяцы считаются в UTC: параметр ?month=2026-10 → [1 октября 00:00 UTC; 1 ноября 00:00 UTC). */
public final class Months {
    private Months() {
    }

    public static YearMonth parseOrCurrent(String month, Clock clock) {
        if (month == null || month.isBlank()) {
            return YearMonth.now(clock.withZone(ZoneOffset.UTC));
        }
        try {
            return YearMonth.parse(month.trim());
        } catch (DateTimeParseException e) {
            throw ApiException.badRequest("VALIDATION_ERROR", "Месяц должен быть в формате ГГГГ-ММ, например 2026-10");
        }
    }

    public static Instant start(YearMonth month) {
        return month.atDay(1).atStartOfDay().toInstant(ZoneOffset.UTC);
    }

    public static Instant end(YearMonth month) {
        return start(month.plusMonths(1));
    }

    public static YearMonth of(Instant instant) {
        return YearMonth.from(instant.atZone(ZoneOffset.UTC));
    }
}

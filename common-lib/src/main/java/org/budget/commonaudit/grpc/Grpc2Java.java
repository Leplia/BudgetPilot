package org.budget.commonaudit.grpc;

import java.math.BigDecimal;
import java.util.UUID;

/** Преобразования типов protobuf ↔ Java: UUID и деньги передаются строками. */
public final class Grpc2Java {
    private Grpc2Java() {
    }

    public static UUID uuid(String value) {
        return value == null || value.isBlank() ? null : UUID.fromString(value);
    }

    public static String str(UUID value) {
        return value == null ? "" : value.toString();
    }

    public static BigDecimal money(String value) {
        return value == null || value.isBlank() ? null : new BigDecimal(value);
    }

    public static String str(BigDecimal value) {
        return value == null ? "" : value.toPlainString();
    }

    public static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    public static String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }
}

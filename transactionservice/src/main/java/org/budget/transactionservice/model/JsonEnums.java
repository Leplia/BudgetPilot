package org.budget.transactionservice.model;

import java.util.Locale;

/** Перечисления хранятся в БД заглавными (INCOME), а в JSON и параметрах запроса — строчными (income). */
final class JsonEnums {
    private JsonEnums() {
    }

    static String toJson(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    static <E extends Enum<E>> E fromJson(Class<E> type, String value) {
        return value == null ? null : Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
    }
}

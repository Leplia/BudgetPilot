package org.budget.groupservice.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Locale;

/** В БД хранится как LEADER/PARENT/CHILD, в JSON — как leader/parent/child (так ждёт фронт). */
public enum GroupRole {
    LEADER, PARENT, CHILD;

    @JsonValue
    public String json() {
        return name().toLowerCase(Locale.ROOT);
    }

    @JsonCreator
    public static GroupRole fromJson(String value) {
        return value == null ? null : GroupRole.valueOf(value.trim().toUpperCase(Locale.ROOT));
    }
}

package org.budget.groupservice.model;

import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Locale;

/** PERSONAL — личный счёт (только владелец, создаётся автоматически), SHARED — общая группа. В JSON — personal/shared. */
public enum GroupType {
    PERSONAL, SHARED;

    @JsonValue
    public String json() {
        return name().toLowerCase(Locale.ROOT);
    }
}

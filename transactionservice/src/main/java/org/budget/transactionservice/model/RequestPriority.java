package org.budget.transactionservice.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum RequestPriority {
    LOW, MEDIUM, HIGH;

    @JsonValue
    public String json() {
        return JsonEnums.toJson(this);
    }

    @JsonCreator
    public static RequestPriority fromJson(String value) {
        return JsonEnums.fromJson(RequestPriority.class, value);
    }
}

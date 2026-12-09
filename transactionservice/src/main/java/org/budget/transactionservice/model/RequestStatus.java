package org.budget.transactionservice.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum RequestStatus {
    PENDING, APPROVED, REJECTED;

    @JsonValue
    public String json() {
        return JsonEnums.toJson(this);
    }

    @JsonCreator
    public static RequestStatus fromJson(String value) {
        return JsonEnums.fromJson(RequestStatus.class, value);
    }
}

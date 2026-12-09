package org.budget.transactionservice.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum TransactionType {
    INCOME, EXPENSE;

    @JsonValue
    public String json() {
        return JsonEnums.toJson(this);
    }

    @JsonCreator
    public static TransactionType fromJson(String value) {
        return JsonEnums.fromJson(TransactionType.class, value);
    }
}

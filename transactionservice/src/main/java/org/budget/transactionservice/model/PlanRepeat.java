package org.budget.transactionservice.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Повтор плана: разовый, каждую неделю, каждый месяц. В JSON — none/weekly/monthly. */
public enum PlanRepeat {
    NONE, WEEKLY, MONTHLY;

    @JsonValue
    public String json() {
        return JsonEnums.toJson(this);
    }

    @JsonCreator
    public static PlanRepeat fromJson(String value) {
        return JsonEnums.fromJson(PlanRepeat.class, value);
    }
}

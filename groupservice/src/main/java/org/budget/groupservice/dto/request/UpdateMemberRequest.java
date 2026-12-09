package org.budget.groupservice.dto.request;

import lombok.Getter;
import org.budget.groupservice.model.GroupRole;

import java.math.BigDecimal;

/**
 * PATCH участника: { role?, monthlyLimit? }.
 * Запоминаем, какие поля пришли в JSON, чтобы отличать «не передано» от «передано null»
 * (monthlyLimit: null снимает лимит).
 */
@Getter
public class UpdateMemberRequest {
    private GroupRole role;
    private boolean roleSet;

    private BigDecimal monthlyLimit;
    private boolean monthlyLimitSet;

    public void setRole(GroupRole role) {
        this.role = role;
        this.roleSet = true;
    }

    public void setMonthlyLimit(BigDecimal monthlyLimit) {
        this.monthlyLimit = monthlyLimit;
        this.monthlyLimitSet = true;
    }
}

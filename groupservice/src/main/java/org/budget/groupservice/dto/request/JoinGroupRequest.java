package org.budget.groupservice.dto.request;

import jakarta.validation.constraints.NotBlank;

public record JoinGroupRequest(
        @NotBlank(message = "Введите код приглашения")
        String code
) {
}

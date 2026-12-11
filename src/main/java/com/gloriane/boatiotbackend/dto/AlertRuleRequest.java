package com.gloriane.boatiotbackend.dto;

import com.gloriane.boatiotbackend.entity.Operator;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AlertRuleRequest(@NotBlank(message = "metric is required") String metric,
                               @NotNull(message = "operator is required") Operator operator,
                               double threshold) {
}

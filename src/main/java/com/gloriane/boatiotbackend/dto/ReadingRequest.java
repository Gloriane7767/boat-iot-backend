package com.gloriane.boatiotbackend.dto;

import jakarta.validation.constraints.NotBlank;

public record ReadingRequest(@NotBlank(message = "metric is required") String metric,
                             double value) {
}

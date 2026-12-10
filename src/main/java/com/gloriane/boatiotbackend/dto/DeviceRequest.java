package com.gloriane.boatiotbackend.dto;

import jakarta.validation.constraints.NotBlank;

public record DeviceRequest(
        @NotBlank(message = "name is required") String name,
        String type
) {
}

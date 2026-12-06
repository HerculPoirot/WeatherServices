package com.weatherservices.api.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SavedLocationRequest(
        @NotBlank @Size(max = 120) String name,
        @Size(max = 120) String region,
        @Size(max = 120) String country,
        @DecimalMin("-90") @DecimalMax("90") double latitude,
        @DecimalMin("-180") @DecimalMax("180") double longitude) {
}

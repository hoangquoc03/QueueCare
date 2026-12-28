package org.example.queuecarebackend.facilityservice.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public record FacilityServiceRequest(
        @NotNull UUID serviceId,
        @DecimalMin("0.00") BigDecimal price
) {
}

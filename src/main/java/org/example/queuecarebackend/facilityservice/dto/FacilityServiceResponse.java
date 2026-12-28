package org.example.queuecarebackend.facilityservice.dto;

import org.example.queuecarebackend.common.persistence.RecordStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record FacilityServiceResponse(
        UUID id,
        UUID facilityId,
        UUID serviceId,
        String serviceCode,
        String serviceName,
        BigDecimal price,
        BigDecimal basePrice,
        RecordStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}

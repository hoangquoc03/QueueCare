package org.example.queuecarebackend.medicalservice.dto;

import org.example.queuecarebackend.common.persistence.RecordStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record MedicalServiceResponse(
        UUID id,
        String code,
        String name,
        String description,
        Integer durationMinutes,
        BigDecimal basePrice,
        RecordStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}

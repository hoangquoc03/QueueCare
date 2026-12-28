package org.example.queuecarebackend.doctor.dto;

import org.example.queuecarebackend.common.persistence.RecordStatus;

import java.time.Instant;
import java.util.UUID;

public record SpecialtyResponse(
        UUID id,
        String code,
        String name,
        String description,
        RecordStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}

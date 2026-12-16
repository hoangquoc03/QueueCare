package org.example.queuecarebackend.facility.dto;

import org.example.queuecarebackend.common.persistence.RecordStatus;

import java.time.Instant;
import java.util.UUID;

public record FacilityResponse(
        UUID id,
        UUID organizationId,
        String name,
        String address,
        String email,
        String phone,
        RecordStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}

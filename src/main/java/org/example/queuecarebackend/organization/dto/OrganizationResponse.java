package org.example.queuecarebackend.organization.dto;

import org.example.queuecarebackend.common.persistence.RecordStatus;

import java.time.Instant;
import java.util.UUID;

public record OrganizationResponse(
        UUID id,
        String name,
        String email,
        String phone,
        RecordStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}

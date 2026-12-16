package org.example.queuecarebackend.department.dto;

import org.example.queuecarebackend.common.persistence.RecordStatus;

import java.time.Instant;
import java.util.UUID;

public record DepartmentResponse(
        UUID id,
        UUID facilityId,
        String name,
        String description,
        RecordStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}

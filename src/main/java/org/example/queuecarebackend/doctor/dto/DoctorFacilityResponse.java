package org.example.queuecarebackend.doctor.dto;

import org.example.queuecarebackend.common.persistence.RecordStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record DoctorFacilityResponse(
        UUID id,
        UUID doctorId,
        UUID facilityId,
        String facilityName,
        UUID departmentId,
        String departmentName,
        RecordStatus status,
        LocalDate startDate,
        LocalDate endDate,
        Instant createdAt,
        Instant updatedAt
) {
}

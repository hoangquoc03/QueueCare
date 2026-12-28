package org.example.queuecarebackend.doctor.dto;

import org.example.queuecarebackend.common.persistence.RecordStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record DoctorScheduleResponse(
        UUID id,
        UUID doctorFacilityId,
        UUID facilityId,
        UUID departmentId,
        String departmentName,
        short dayOfWeek,
        LocalTime startTime,
        LocalTime endTime,
        LocalDate effectiveFrom,
        LocalDate effectiveTo,
        int maxPatients,
        RecordStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}

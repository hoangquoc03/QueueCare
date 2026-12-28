package org.example.queuecarebackend.doctor.dto;

import org.example.queuecarebackend.doctor.entity.ScheduleExceptionType;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record ScheduleExceptionResponse(
        UUID id,
        UUID doctorScheduleId,
        UUID doctorFacilityId,
        LocalDate exceptionDate,
        LocalTime startTime,
        LocalTime endTime,
        ScheduleExceptionType exceptionType,
        String reason,
        Instant createdAt,
        Instant updatedAt
) {
}

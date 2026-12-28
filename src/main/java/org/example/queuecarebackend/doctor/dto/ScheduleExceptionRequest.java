package org.example.queuecarebackend.doctor.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.example.queuecarebackend.doctor.entity.ScheduleExceptionType;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record ScheduleExceptionRequest(
        UUID doctorScheduleId,
        @NotNull UUID doctorFacilityId,
        @NotNull LocalDate exceptionDate,
        LocalTime startTime,
        LocalTime endTime,
        @NotNull ScheduleExceptionType exceptionType,
        @Size(max = 500) String reason
) {
}

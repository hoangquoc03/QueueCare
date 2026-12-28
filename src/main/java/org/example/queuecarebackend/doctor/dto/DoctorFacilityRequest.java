package org.example.queuecarebackend.doctor.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public record DoctorFacilityRequest(
        @NotNull UUID facilityId,
        @NotNull UUID departmentId,
        @NotNull LocalDate startDate,
        LocalDate endDate
) {
}

package org.example.queuecarebackend.doctor.dto;

import org.example.queuecarebackend.common.persistence.RecordStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record DoctorResponse(
        UUID id,
        UUID accountId,
        String doctorCode,
        String fullName,
        LocalDate dateOfBirth,
        String gender,
        String email,
        String phone,
        String avatarUrl,
        String licenseNumber,
        String qualification,
        Integer experienceYears,
        String biography,
        RecordStatus status,
        List<DoctorSpecialtyResponse> specialties,
        Instant createdAt,
        Instant updatedAt
) {
}

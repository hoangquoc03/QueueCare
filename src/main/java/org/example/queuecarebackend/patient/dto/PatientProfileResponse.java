package org.example.queuecarebackend.patient.dto;

import org.example.queuecarebackend.patient.entity.PatientGender;
import org.example.queuecarebackend.patient.entity.PatientProfileStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record PatientProfileResponse(
        UUID id,
        String patientCode,
        UUID accountId,
        String fullName,
        LocalDate dateOfBirth,
        PatientGender gender,
        String phone,
        String email,
        String address,
        PatientProfileStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}

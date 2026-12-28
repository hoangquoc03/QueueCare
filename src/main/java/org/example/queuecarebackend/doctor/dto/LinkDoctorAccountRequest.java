package org.example.queuecarebackend.doctor.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record LinkDoctorAccountRequest(@NotNull UUID accountId) {
}

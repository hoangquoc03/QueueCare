package org.example.queuecarebackend.patient.dto;

import jakarta.validation.constraints.NotNull;
import org.example.queuecarebackend.patient.entity.PatientProfileStatus;

public record PatientProfileStatusRequest(
        @NotNull(message = "Trạng thái không được để trống")
        PatientProfileStatus status
) {
}

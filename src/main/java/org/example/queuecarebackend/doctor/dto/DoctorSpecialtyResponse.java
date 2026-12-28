package org.example.queuecarebackend.doctor.dto;

import org.example.queuecarebackend.common.persistence.RecordStatus;

import java.util.UUID;

public record DoctorSpecialtyResponse(
        UUID specialtyId,
        String code,
        String name,
        RecordStatus status,
        boolean primary
) {
}

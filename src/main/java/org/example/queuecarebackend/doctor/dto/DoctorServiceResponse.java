package org.example.queuecarebackend.doctor.dto;

import org.example.queuecarebackend.common.persistence.RecordStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record DoctorServiceResponse(
        UUID id,
        UUID doctorId,
        UUID facilityServiceId,
        UUID facilityId,
        String facilityName,
        UUID serviceId,
        String serviceName,
        BigDecimal price,
        RecordStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}

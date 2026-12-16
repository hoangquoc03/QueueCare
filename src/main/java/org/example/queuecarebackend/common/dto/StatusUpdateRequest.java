package org.example.queuecarebackend.common.dto;

import jakarta.validation.constraints.NotNull;
import org.example.queuecarebackend.common.persistence.RecordStatus;

public record StatusUpdateRequest(
        @NotNull(message = "Trạng thái không được để trống")
        RecordStatus status
) {
}

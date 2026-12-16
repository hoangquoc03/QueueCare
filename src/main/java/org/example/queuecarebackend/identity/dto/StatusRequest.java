package org.example.queuecarebackend.identity.dto;

import jakarta.validation.constraints.NotNull;
import org.example.queuecarebackend.identity.entity.AccountStatus;

public record StatusRequest(@NotNull AccountStatus status) {
}

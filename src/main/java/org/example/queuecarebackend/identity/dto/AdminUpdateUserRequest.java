package org.example.queuecarebackend.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdminUpdateUserRequest(
        @NotBlank @Size(max = 150) String fullName,
        @Size(max = 30) String phone
) {
}

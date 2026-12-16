package org.example.queuecarebackend.identity.dto;

import jakarta.validation.constraints.NotBlank;

public record TokenRequest(
        @NotBlank(message = "Refresh token không được để trống")
        String refreshToken
) {
}

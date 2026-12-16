package org.example.queuecarebackend.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @NotBlank(message = "Họ tên không được để trống")
        @Size(max = 150, message = "Họ tên không được vượt quá 150 ký tự")
        String fullName,
        @Size(max = 30, message = "Số điện thoại không được vượt quá 30 ký tự")
        String phone
) {
}

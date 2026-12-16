package org.example.queuecarebackend.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank(message = "Mật khẩu hiện tại không được để trống")
        String currentPassword,
        @NotBlank(message = "Mật khẩu mới không được để trống")
        @Size(min = 10, max = 72, message = "Mật khẩu mới phải từ 10 đến 72 ký tự")
        String newPassword
) {
}

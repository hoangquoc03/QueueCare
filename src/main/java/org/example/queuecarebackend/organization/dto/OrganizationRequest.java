package org.example.queuecarebackend.organization.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record OrganizationRequest(
        @NotBlank(message = "Tên tổ chức không được để trống")
        @Size(max = 150, message = "Tên tổ chức không được vượt quá 150 ký tự")
        String name,

        @Email(message = "Email không đúng định dạng")
        @Size(max = 254, message = "Email không được vượt quá 254 ký tự")
        String email,

        @Pattern(
                regexp = "^$|^\\+?[0-9][0-9 ()-]{6,19}$",
                message = "Số điện thoại không hợp lệ"
        )
        String phone
) {
}

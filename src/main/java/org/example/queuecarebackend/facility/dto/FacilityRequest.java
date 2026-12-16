package org.example.queuecarebackend.facility.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record FacilityRequest(
        @NotNull(message = "Tổ chức không được để trống")
        UUID organizationId,

        @NotBlank(message = "Tên cơ sở không được để trống")
        @Size(max = 150, message = "Tên cơ sở không được vượt quá 150 ký tự")
        String name,

        @NotBlank(message = "Địa chỉ không được để trống")
        @Size(max = 500, message = "Địa chỉ không được vượt quá 500 ký tự")
        String address,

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

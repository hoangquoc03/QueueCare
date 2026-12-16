package org.example.queuecarebackend.department.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record DepartmentRequest(
        @NotNull(message = "Cơ sở y tế không được để trống")
        UUID facilityId,

        @NotBlank(message = "Tên khoa/phòng không được để trống")
        @Size(max = 150, message = "Tên khoa/phòng không được vượt quá 150 ký tự")
        String name,

        @Size(max = 500, message = "Mô tả không được vượt quá 500 ký tự")
        String description
) {
}

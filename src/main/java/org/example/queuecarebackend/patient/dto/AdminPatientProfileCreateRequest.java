package org.example.queuecarebackend.patient.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import org.example.queuecarebackend.patient.entity.PatientGender;

import java.time.LocalDate;
import java.util.UUID;

public record AdminPatientProfileCreateRequest(
        @NotNull(message = "Tài khoản không được để trống")
        UUID accountId,

        @NotBlank(message = "Họ tên không được để trống")
        @Size(max = 150, message = "Họ tên không được vượt quá 150 ký tự")
        String fullName,

        @NotNull(message = "Ngày sinh không được để trống")
        @PastOrPresent(message = "Ngày sinh không được ở tương lai")
        LocalDate dateOfBirth,

        PatientGender gender,

        @Pattern(
                regexp = "^$|^\\+?[0-9][0-9 ()-]{6,19}$",
                message = "Số điện thoại không hợp lệ"
        )
        String phone,

        @Email(message = "Email không đúng định dạng")
        @Size(max = 254, message = "Email không được vượt quá 254 ký tự")
        String email,

        @Size(max = 500, message = "Địa chỉ không được vượt quá 500 ký tự")
        String address
) {
}

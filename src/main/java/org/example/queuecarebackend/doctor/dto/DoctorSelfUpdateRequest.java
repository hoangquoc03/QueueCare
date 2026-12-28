package org.example.queuecarebackend.doctor.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record DoctorSelfUpdateRequest(
        @Size(max = 150) String fullName,
        @PastOrPresent LocalDate dateOfBirth,
        @Size(max = 20) String gender,
        @Email @Size(max = 254) String email,
        @Pattern(regexp = "^$|^\\+?[0-9][0-9 ()-]{6,19}$") @Size(max = 30) String phone,
        @Size(max = 500) String avatarUrl,
        String biography
) {
}

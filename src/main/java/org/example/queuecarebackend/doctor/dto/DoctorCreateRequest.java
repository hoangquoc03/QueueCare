package org.example.queuecarebackend.doctor.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record DoctorCreateRequest(
        @NotBlank @Size(max = 30) String doctorCode,
        @NotBlank @Size(max = 150) String fullName,
        @PastOrPresent LocalDate dateOfBirth,
        @Size(max = 20) String gender,
        @Email @Size(max = 254) String email,
        @Pattern(regexp = "^$|^\\+?[0-9][0-9 ()-]{6,19}$") @Size(max = 30) String phone,
        @Size(max = 500) String avatarUrl,
        @Size(max = 100) String licenseNumber,
        @Size(max = 150) String qualification,
        @Min(0) Integer experienceYears,
        String biography,
        List<UUID> specialtyIds,
        UUID primarySpecialtyId,
        @Valid List<DoctorFacilityInput> assignments
) {
}

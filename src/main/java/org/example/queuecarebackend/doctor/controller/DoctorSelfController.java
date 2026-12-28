package org.example.queuecarebackend.doctor.controller;

import jakarta.validation.Valid;
import org.example.queuecarebackend.common.response.ApiResponse;
import org.example.queuecarebackend.doctor.dto.DoctorFacilityResponse;
import org.example.queuecarebackend.doctor.dto.DoctorResponse;
import org.example.queuecarebackend.doctor.dto.DoctorSelfUpdateRequest;
import org.example.queuecarebackend.doctor.dto.DoctorServiceResponse;
import org.example.queuecarebackend.doctor.service.DoctorSelfService;
import org.example.queuecarebackend.doctor.service.DoctorServiceManagementService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/doctors/me")
@PreAuthorize("hasAuthority('ROLE_DOCTOR')")
public class DoctorSelfController {
    private final DoctorSelfService doctorService;
    private final DoctorServiceManagementService doctorServiceManagementService;

    public DoctorSelfController(
            DoctorSelfService doctorService,
            DoctorServiceManagementService doctorServiceManagementService
    ) {
        this.doctorService = doctorService;
        this.doctorServiceManagementService = doctorServiceManagementService;
    }

    @GetMapping
    public ApiResponse<DoctorResponse> getProfile() {
        return ApiResponse.success("Lấy hồ sơ bác sĩ thành công", doctorService.getProfile());
    }

    @PatchMapping
    public ApiResponse<DoctorResponse> updateProfile(@Valid @RequestBody DoctorSelfUpdateRequest request) {
        return ApiResponse.success("Cập nhật hồ sơ bác sĩ thành công", doctorService.updateProfile(request));
    }

    @GetMapping("/facilities")
    public ApiResponse<List<DoctorFacilityResponse>> getFacilities() {
        return ApiResponse.success("Lấy danh sách cơ sở được phân công thành công",
                doctorService.getFacilities());
    }

    @GetMapping("/services")
    public ApiResponse<List<DoctorServiceResponse>> getServices() {
        return ApiResponse.success("Lấy dịch vụ được phân công thành công",
                doctorServiceManagementService.listForCurrentDoctor());
    }
}

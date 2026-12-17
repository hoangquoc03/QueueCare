package org.example.queuecarebackend.patient.controller;

import jakarta.validation.Valid;
import org.example.queuecarebackend.common.response.ApiResponse;
import org.example.queuecarebackend.common.response.PageResponse;
import org.example.queuecarebackend.patient.dto.AdminPatientProfileCreateRequest;
import org.example.queuecarebackend.patient.dto.PatientProfileResponse;
import org.example.queuecarebackend.patient.dto.PatientProfileStatusRequest;
import org.example.queuecarebackend.patient.dto.PatientProfileUpdateRequest;
import org.example.queuecarebackend.patient.service.PatientProfileService;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/patients")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class AdminPatientProfileController {
    private final PatientProfileService patientProfileService;

    public AdminPatientProfileController(PatientProfileService patientProfileService) {
        this.patientProfileService = patientProfileService;
    }

    @GetMapping
    public ApiResponse<PageResponse<PatientProfileResponse>> findAll(
            @PageableDefault(size = 20, sort = "createdAt") Pageable pageable
    ) {
        return ApiResponse.success(
                "Lấy danh sách hồ sơ bệnh nhân thành công",
                patientProfileService.findAllForSystemAdmin(pageable)
        );
    }

    @GetMapping("/{id}")
    public ApiResponse<PatientProfileResponse> findById(@PathVariable UUID id) {
        return ApiResponse.success(
                "Lấy thông tin hồ sơ bệnh nhân thành công",
                patientProfileService.findForSystemAdmin(id)
        );
    }

    @PostMapping
    public ResponseEntity<ApiResponse<PatientProfileResponse>> create(
            @Valid @RequestBody AdminPatientProfileCreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.success(
                        "Tạo hồ sơ bệnh nhân thành công",
                        patientProfileService.createForSystemAdmin(request)
                )
        );
    }

    @PatchMapping("/{id}")
    public ApiResponse<PatientProfileResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody PatientProfileUpdateRequest request
    ) {
        return ApiResponse.success(
                "Cập nhật hồ sơ bệnh nhân thành công",
                patientProfileService.updateForSystemAdmin(id, request)
        );
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<PatientProfileResponse> changeStatus(
            @PathVariable UUID id,
            @Valid @RequestBody PatientProfileStatusRequest request
    ) {
        return ApiResponse.success(
                "Cập nhật trạng thái hồ sơ bệnh nhân thành công",
                patientProfileService.changeStatusForSystemAdmin(id, request)
        );
    }
}

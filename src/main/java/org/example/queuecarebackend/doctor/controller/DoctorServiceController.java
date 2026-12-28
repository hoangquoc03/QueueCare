package org.example.queuecarebackend.doctor.controller;

import jakarta.validation.Valid;
import org.example.queuecarebackend.common.dto.StatusUpdateRequest;
import org.example.queuecarebackend.common.response.ApiResponse;
import org.example.queuecarebackend.doctor.dto.DoctorServiceRequest;
import org.example.queuecarebackend.doctor.dto.DoctorServiceResponse;
import org.example.queuecarebackend.doctor.service.DoctorServiceManagementService;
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

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/doctors/{doctorId}/services")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class DoctorServiceController {
    private final DoctorServiceManagementService service;

    public DoctorServiceController(DoctorServiceManagementService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<List<DoctorServiceResponse>> list(@PathVariable UUID doctorId) {
        return ApiResponse.success("Lấy danh sách dịch vụ của bác sĩ thành công", service.list(doctorId));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<DoctorServiceResponse>> add(
            @PathVariable UUID doctorId,
            @Valid @RequestBody DoctorServiceRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.success("Gán dịch vụ cho bác sĩ thành công",
                        service.add(doctorId, request.facilityServiceId()))
        );
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<DoctorServiceResponse> changeStatus(
            @PathVariable UUID doctorId,
            @PathVariable UUID id,
            @Valid @RequestBody StatusUpdateRequest request
    ) {
        return ApiResponse.success("Cập nhật trạng thái dịch vụ của bác sĩ thành công",
                service.changeStatus(doctorId, id, request.status()));
    }
}

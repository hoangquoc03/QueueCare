package org.example.queuecarebackend.facilityservice.controller;

import jakarta.validation.Valid;
import org.example.queuecarebackend.common.dto.StatusUpdateRequest;
import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.common.response.ApiResponse;
import org.example.queuecarebackend.facilityservice.dto.FacilityServiceRequest;
import org.example.queuecarebackend.facilityservice.dto.FacilityServiceResponse;
import org.example.queuecarebackend.facilityservice.service.FacilityServiceManagementService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/facilities/{facilityId}/services")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class FacilityServiceController {
    private final FacilityServiceManagementService service;

    public FacilityServiceController(FacilityServiceManagementService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<List<FacilityServiceResponse>> list(
            @PathVariable UUID facilityId,
            @RequestParam(required = false) String status
    ) {
        return ApiResponse.success("Lấy danh sách dịch vụ của cơ sở thành công",
                service.list(facilityId, parseStatus(status)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<FacilityServiceResponse>> create(
            @PathVariable UUID facilityId,
            @Valid @RequestBody FacilityServiceRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.success("Thêm dịch vụ cho cơ sở thành công", service.create(facilityId, request))
        );
    }

    @PutMapping("/{id}")
    public ApiResponse<FacilityServiceResponse> update(
            @PathVariable UUID facilityId,
            @PathVariable UUID id,
            @Valid @RequestBody FacilityServiceRequest request
    ) {
        return ApiResponse.success("Cập nhật dịch vụ của cơ sở thành công",
                service.update(facilityId, id, request));
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<FacilityServiceResponse> changeStatus(
            @PathVariable UUID facilityId,
            @PathVariable UUID id,
            @Valid @RequestBody StatusUpdateRequest request
    ) {
        return ApiResponse.success("Cập nhật trạng thái dịch vụ của cơ sở thành công",
                service.changeStatus(facilityId, id, request.status()));
    }

    private RecordStatus parseStatus(String value) {
        if (value == null || value.isBlank() || "ALL".equalsIgnoreCase(value.trim())) {
            return null;
        }
        try {
            return RecordStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BusinessException("Trạng thái dịch vụ không hợp lệ", HttpStatus.BAD_REQUEST);
        }
    }
}

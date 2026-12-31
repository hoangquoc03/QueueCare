package org.example.queuecarebackend.medicalservice.controller;

import jakarta.validation.Valid;
import org.example.queuecarebackend.common.dto.StatusUpdateRequest;
import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.common.persistence.DiscoveryQuerySupport;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.common.response.ApiResponse;
import org.example.queuecarebackend.common.response.PageResponse;
import org.example.queuecarebackend.medicalservice.dto.MedicalServiceRequest;
import org.example.queuecarebackend.medicalservice.dto.MedicalServiceResponse;
import org.example.queuecarebackend.medicalservice.service.MedicalServiceManagementService;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;
import java.util.UUID;

@RestController
public class MedicalServiceController {
    private final MedicalServiceManagementService service;

    public MedicalServiceController(MedicalServiceManagementService service) {
        this.service = service;
    }

    @GetMapping("/api/v1/services")
    public ApiResponse<PageResponse<MedicalServiceResponse>> listPublic(
            @RequestParam MultiValueMap<String, String> parameters
    ) {
        return ApiResponse.success("Lấy danh sách dịch vụ thành công",
                service.listPublic(
                        DiscoveryQuerySupport.singleValue(parameters.get("keyword"), "keyword"),
                        pageable(parameters)
                ));
    }

    @GetMapping("/api/v1/admin/services")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<PageResponse<MedicalServiceResponse>> listAdmin(
            @RequestParam MultiValueMap<String, String> parameters
    ) {
        return ApiResponse.success("Lấy danh sách dịch vụ quản trị thành công",
                service.list(status(parameters), true, pageable(parameters)));
    }

    @PostMapping("/api/v1/admin/services")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<ApiResponse<MedicalServiceResponse>> create(
            @Valid @RequestBody MedicalServiceRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.success("Tạo dịch vụ thành công", service.create(request))
        );
    }

    @PutMapping("/api/v1/admin/services/{id}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<MedicalServiceResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody MedicalServiceRequest request
    ) {
        return ApiResponse.success("Cập nhật dịch vụ thành công", service.update(id, request));
    }

    @PatchMapping("/api/v1/admin/services/{id}/status")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<MedicalServiceResponse> changeStatus(
            @PathVariable UUID id,
            @Valid @RequestBody StatusUpdateRequest request
    ) {
        return ApiResponse.success("Cập nhật trạng thái dịch vụ thành công",
                service.changeStatus(id, request.status()));
    }

    private RecordStatus status(MultiValueMap<String, String> parameters) {
        String value = DiscoveryQuerySupport.singleValue(parameters.get("status"), "status");
        if (value == null || value.isBlank() || "ALL".equalsIgnoreCase(value.trim())) {
            return null;
        }
        try {
            return RecordStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BusinessException("Trạng thái dịch vụ không hợp lệ", HttpStatus.BAD_REQUEST);
        }
    }

    private Pageable pageable(MultiValueMap<String, String> parameters) {
        return DiscoveryQuerySupport.fromRawParameters(
                parameters.get("page"), parameters.get("size"), parameters.get("sort")
        );
    }
}

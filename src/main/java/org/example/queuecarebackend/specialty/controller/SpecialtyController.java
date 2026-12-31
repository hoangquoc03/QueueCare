package org.example.queuecarebackend.specialty.controller;

import jakarta.validation.Valid;
import org.example.queuecarebackend.common.dto.StatusUpdateRequest;
import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.common.persistence.DiscoveryQuerySupport;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.common.response.ApiResponse;
import org.example.queuecarebackend.common.response.PageResponse;
import org.example.queuecarebackend.doctor.dto.SpecialtyRequest;
import org.example.queuecarebackend.doctor.dto.SpecialtyResponse;
import org.example.queuecarebackend.specialty.service.SpecialtyManagementService;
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
public class SpecialtyController {
    private final SpecialtyManagementService specialtyService;

    public SpecialtyController(SpecialtyManagementService specialtyService) {
        this.specialtyService = specialtyService;
    }

    @GetMapping("/api/v1/specialties")
    public ApiResponse<PageResponse<SpecialtyResponse>> publicList(
            @RequestParam MultiValueMap<String, String> parameters
    ) {
        return ApiResponse.success("Lấy danh sách chuyên khoa thành công",
                specialtyService.listPublic(
                        DiscoveryQuerySupport.singleValue(parameters.get("keyword"), "keyword"),
                        pageable(parameters)
                ));
    }

    @GetMapping("/api/v1/admin/specialties")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<PageResponse<SpecialtyResponse>> adminList(
            @RequestParam MultiValueMap<String, String> parameters
    ) {
        return ApiResponse.success("Lấy danh sách chuyên khoa quản trị thành công",
                specialtyService.list(status(parameters), true, pageable(parameters)));
    }

    @PostMapping("/api/v1/admin/specialties")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<ApiResponse<SpecialtyResponse>> create(
            @Valid @RequestBody SpecialtyRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.success("Tạo chuyên khoa thành công", specialtyService.create(request))
        );
    }

    @PutMapping("/api/v1/admin/specialties/{id}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<SpecialtyResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody SpecialtyRequest request
    ) {
        return ApiResponse.success("Cập nhật chuyên khoa thành công", specialtyService.update(id, request));
    }

    @PatchMapping("/api/v1/admin/specialties/{id}/status")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<SpecialtyResponse> changeStatus(
            @PathVariable UUID id,
            @Valid @RequestBody StatusUpdateRequest request
    ) {
        return ApiResponse.success("Cập nhật trạng thái chuyên khoa thành công",
                specialtyService.changeStatus(id, request.status()));
    }

    private RecordStatus status(MultiValueMap<String, String> parameters) {
        String value = DiscoveryQuerySupport.singleValue(parameters.get("status"), "status");
        if (value == null || value.isBlank() || "ALL".equalsIgnoreCase(value.trim())) {
            return null;
        }
        try {
            return RecordStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BusinessException("Trạng thái chuyên khoa không hợp lệ", HttpStatus.BAD_REQUEST);
        }
    }

    private Pageable pageable(MultiValueMap<String, String> parameters) {
        return DiscoveryQuerySupport.fromRawParameters(
                parameters.get("page"), parameters.get("size"), parameters.get("sort")
        );
    }
}

package org.example.queuecarebackend.department.controller;

import jakarta.validation.Valid;
import org.example.queuecarebackend.common.dto.StatusUpdateRequest;
import org.example.queuecarebackend.common.persistence.DiscoveryQuerySupport;
import org.example.queuecarebackend.common.response.ApiResponse;
import org.example.queuecarebackend.common.response.PageResponse;
import org.example.queuecarebackend.department.dto.DepartmentRequest;
import org.example.queuecarebackend.department.dto.DepartmentResponse;
import org.example.queuecarebackend.department.service.DepartmentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/departments")
public class DepartmentController {
    private final DepartmentService departmentService;

    public DepartmentController(DepartmentService departmentService) {
        this.departmentService = departmentService;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<ApiResponse<DepartmentResponse>> create(
            @Valid @RequestBody DepartmentRequest request
    ) {
        DepartmentResponse response = departmentService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Tạo khoa/phòng thành công", response));
    }

    @GetMapping
    public ApiResponse<PageResponse<DepartmentResponse>> findAll(
            @RequestParam MultiValueMap<String, String> queryParameters
    ) {
        return ApiResponse.success(
                "Lấy danh sách khoa/phòng thành công",
                departmentService.findAll(
                        DiscoveryQuerySupport.singleValue(queryParameters.get("keyword"), "keyword"),
                        DiscoveryQuerySupport.fromRawParameters(
                                queryParameters.get("page"),
                                queryParameters.get("size"),
                                queryParameters.get("sort")
                        )
                )
        );
    }

    @GetMapping("/{id}")
    public ApiResponse<DepartmentResponse> findById(@PathVariable UUID id) {
        return ApiResponse.success("Lấy thông tin khoa/phòng thành công", departmentService.findById(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<DepartmentResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody DepartmentRequest request
    ) {
        return ApiResponse.success("Cập nhật khoa/phòng thành công", departmentService.update(id, request));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<DepartmentResponse> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody StatusUpdateRequest request
    ) {
        return ApiResponse.success(
                "Cập nhật trạng thái khoa/phòng thành công",
                departmentService.updateStatus(id, request)
        );
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<Void> deactivate(@PathVariable UUID id) {
        departmentService.deactivate(id);
        return ResponseEntity.noContent().build();
    }
}

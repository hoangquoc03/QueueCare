package org.example.queuecarebackend.department.controller;

import org.example.queuecarebackend.common.persistence.DiscoveryQuerySupport;
import org.example.queuecarebackend.common.response.ApiResponse;
import org.example.queuecarebackend.common.response.PageResponse;
import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.department.dto.DepartmentResponse;
import org.example.queuecarebackend.department.dto.DepartmentStatusFilter;
import org.example.queuecarebackend.department.service.DepartmentService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
public class DepartmentAdminController {
    private final DepartmentService departmentService;

    public DepartmentAdminController(DepartmentService departmentService) {
        this.departmentService = departmentService;
    }

    @GetMapping("/departments")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<PageResponse<DepartmentResponse>> findAll(
            @RequestParam MultiValueMap<String, String> queryParameters
    ) {
        return ApiResponse.success(
                "Lấy danh sách khoa/phòng quản trị thành công",
                departmentService.findForAdministration(
                        DiscoveryQuerySupport.singleValue(
                                queryParameters.get("keyword"),
                                "keyword"
                        ),
                        parseOptionalFacilityId(DiscoveryQuerySupport.singleValue(
                                queryParameters.get("facilityId"),
                                "facilityId"
                        )),
                        parseStatusFilter(DiscoveryQuerySupport.singleValue(
                                queryParameters.get("status"),
                                "status"
                        )),
                        DiscoveryQuerySupport.fromRawParameters(
                                queryParameters.get("page"),
                                queryParameters.get("size"),
                                queryParameters.get("sort")
                        )
                )
        );
    }

    @GetMapping("/departments/{id}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<DepartmentResponse> findById(@PathVariable UUID id) {
        return ApiResponse.success(
                "Lấy thông tin khoa/phòng quản trị thành công",
                departmentService.findForAdministration(id)
        );
    }

    @GetMapping("/facilities/{facilityId}/departments")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<PageResponse<DepartmentResponse>> findByFacility(
            @PathVariable UUID facilityId,
            @RequestParam MultiValueMap<String, String> queryParameters
    ) {
        return ApiResponse.success(
                "Lấy danh sách khoa/phòng quản trị theo cơ sở thành công",
                departmentService.findForAdministration(
                        DiscoveryQuerySupport.singleValue(
                                queryParameters.get("keyword"),
                                "keyword"
                        ),
                        facilityId,
                        parseStatusFilter(DiscoveryQuerySupport.singleValue(
                                queryParameters.get("status"),
                                "status"
                        )),
                        DiscoveryQuerySupport.fromRawParameters(
                                queryParameters.get("page"),
                                queryParameters.get("size"),
                                queryParameters.get("sort")
                        )
                )
        );
    }

    private UUID parseOptionalFacilityId(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(value.trim());
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(
                    "Mã cơ sở y tế không đúng định dạng.",
                    HttpStatus.BAD_REQUEST
            );
        }
    }

    private DepartmentStatusFilter parseStatusFilter(String value) {
        if (value == null || value.isBlank()) {
            return DepartmentStatusFilter.ALL;
        }
        try {
            return DepartmentStatusFilter.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(
                    "Trạng thái khoa/phòng không hợp lệ. Chỉ chấp nhận ALL, ACTIVE hoặc INACTIVE.",
                    HttpStatus.BAD_REQUEST
            );
        }
    }
}

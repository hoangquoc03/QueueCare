package org.example.queuecarebackend.department.controller;

import org.example.queuecarebackend.common.response.ApiResponse;
import org.example.queuecarebackend.common.response.PageResponse;
import org.example.queuecarebackend.department.dto.DepartmentResponse;
import org.example.queuecarebackend.department.service.DepartmentService;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/facilities/{facilityId}/departments")
public class FacilityDepartmentController {
    private final DepartmentService departmentService;

    public FacilityDepartmentController(DepartmentService departmentService) {
        this.departmentService = departmentService;
    }

    @GetMapping
    public ApiResponse<PageResponse<DepartmentResponse>> findByFacility(
            @PathVariable UUID facilityId,
            @PageableDefault(size = 20, sort = "name") Pageable pageable
    ) {
        return ApiResponse.success(
                "Lấy danh sách khoa/phòng thuộc cơ sở thành công",
                departmentService.findByFacility(facilityId, pageable)
        );
    }
}

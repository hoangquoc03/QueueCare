package org.example.queuecarebackend.facility.controller;

import org.example.queuecarebackend.common.persistence.DiscoveryQuerySupport;
import org.example.queuecarebackend.common.response.ApiResponse;
import org.example.queuecarebackend.common.response.PageResponse;
import org.example.queuecarebackend.facility.dto.FacilityResponse;
import org.example.queuecarebackend.facility.dto.FacilityStatusFilter;
import org.example.queuecarebackend.facility.service.FacilityService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
public class FacilityAdminController {
    private final FacilityService facilityService;

    public FacilityAdminController(FacilityService facilityService) {
        this.facilityService = facilityService;
    }

    @GetMapping("/facilities")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<PageResponse<FacilityResponse>> findAll(
            @RequestParam MultiValueMap<String, String> queryParameters
    ) {
        String organizationId = DiscoveryQuerySupport.singleValue(
                queryParameters.get("organizationId"),
                "organizationId"
        );
        return ApiResponse.success(
                "Lấy danh sách cơ sở y tế quản trị thành công",
                facilityService.findForAdministration(
                        DiscoveryQuerySupport.singleValue(
                                queryParameters.get("keyword"),
                                "keyword"
                        ),
                        DiscoveryQuerySupport.singleValue(
                                queryParameters.get("address"),
                                "address"
                        ),
                        parseOptionalUuid(organizationId),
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

    @GetMapping("/facilities/{id}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<FacilityResponse> findById(@PathVariable UUID id) {
        return ApiResponse.success(
                "Lấy thông tin cơ sở y tế quản trị thành công",
                facilityService.findForAdministration(id)
        );
    }

    @GetMapping("/organizations/{organizationId}/facilities")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<PageResponse<FacilityResponse>> findByOrganization(
            @PathVariable UUID organizationId,
            @RequestParam MultiValueMap<String, String> queryParameters
    ) {
        return ApiResponse.success(
                "Lấy danh sách cơ sở y tế quản trị theo tổ chức thành công",
                facilityService.findForAdministration(
                        DiscoveryQuerySupport.singleValue(
                                queryParameters.get("keyword"),
                                "keyword"
                        ),
                        DiscoveryQuerySupport.singleValue(
                                queryParameters.get("address"),
                                "address"
                        ),
                        organizationId,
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

    private UUID parseOptionalUuid(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(value.trim());
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Mã tổ chức không đúng định dạng."
            );
        }
    }

    private FacilityStatusFilter parseStatusFilter(String value) {
        if (value == null || value.isBlank()) {
            return FacilityStatusFilter.ALL;
        }
        try {
            return FacilityStatusFilter.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Trạng thái cơ sở y tế không hợp lệ. Chỉ chấp nhận ALL, ACTIVE hoặc INACTIVE."
            );
        }
    }
}

package org.example.queuecarebackend.facility.controller;

import jakarta.validation.Valid;
import org.example.queuecarebackend.common.dto.StatusUpdateRequest;
import org.example.queuecarebackend.common.persistence.DiscoveryQuerySupport;
import org.example.queuecarebackend.common.response.ApiResponse;
import org.example.queuecarebackend.common.response.PageResponse;
import org.example.queuecarebackend.facility.dto.FacilityRequest;
import org.example.queuecarebackend.facility.dto.FacilityResponse;
import org.example.queuecarebackend.facility.service.FacilityService;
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
@RequestMapping("/api/v1")
public class FacilityController {
    private final FacilityService facilityService;

    public FacilityController(FacilityService facilityService) {
        this.facilityService = facilityService;
    }

    @PostMapping("/facilities")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<ApiResponse<FacilityResponse>> create(@Valid @RequestBody FacilityRequest request) {
        FacilityResponse response = facilityService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Tạo cơ sở y tế thành công", response));
    }

    @GetMapping("/facilities")
    public ApiResponse<PageResponse<FacilityResponse>> findAll(
            @RequestParam MultiValueMap<String, String> queryParameters
    ) {
        return ApiResponse.success(
                "Lấy danh sách cơ sở y tế thành công",
                facilityService.findAll(
                        DiscoveryQuerySupport.singleValue(queryParameters.get("keyword"), "keyword"),
                        DiscoveryQuerySupport.singleValue(queryParameters.get("address"), "address"),
                        DiscoveryQuerySupport.fromRawParameters(
                                queryParameters.get("page"),
                                queryParameters.get("size"),
                                queryParameters.get("sort")
                        )
                )
        );
    }

    @GetMapping("/facilities/{id}")
    public ApiResponse<FacilityResponse> findById(@PathVariable UUID id) {
        return ApiResponse.success("Lấy thông tin cơ sở y tế thành công", facilityService.findById(id));
    }

    @GetMapping("/organizations/{organizationId}/facilities")
    public ApiResponse<PageResponse<FacilityResponse>> findByOrganization(
            @PathVariable UUID organizationId,
            @RequestParam MultiValueMap<String, String> queryParameters
    ) {
        return ApiResponse.success(
                "Lấy danh sách cơ sở thuộc tổ chức thành công",
                facilityService.findByOrganization(
                        organizationId,
                        DiscoveryQuerySupport.singleValue(queryParameters.get("keyword"), "keyword"),
                        DiscoveryQuerySupport.singleValue(queryParameters.get("address"), "address"),
                        DiscoveryQuerySupport.fromRawParameters(
                                queryParameters.get("page"),
                                queryParameters.get("size"),
                                queryParameters.get("sort")
                        )
                )
        );
    }

    @PutMapping("/facilities/{id}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<FacilityResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody FacilityRequest request
    ) {
        return ApiResponse.success("Cập nhật cơ sở y tế thành công", facilityService.update(id, request));
    }

    @PatchMapping("/facilities/{id}/status")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<FacilityResponse> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody StatusUpdateRequest request
    ) {
        return ApiResponse.success(
                "Cập nhật trạng thái cơ sở thành công",
                facilityService.updateStatus(id, request)
        );
    }

    @DeleteMapping("/facilities/{id}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<Void> deactivate(@PathVariable UUID id) {
        facilityService.deactivate(id);
        return ResponseEntity.noContent().build();
    }
}

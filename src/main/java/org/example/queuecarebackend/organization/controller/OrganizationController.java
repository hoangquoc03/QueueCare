
package org.example.queuecarebackend.organization.controller;

import java.util.UUID;

import org.example.queuecarebackend.common.dto.StatusUpdateRequest;
import org.example.queuecarebackend.common.persistence.DiscoveryQuerySupport;
import org.example.queuecarebackend.common.response.ApiResponse;
import org.example.queuecarebackend.common.response.PageResponse;
import org.example.queuecarebackend.organization.dto.OrganizationRequest;
import org.example.queuecarebackend.organization.dto.OrganizationResponse;
import org.example.queuecarebackend.organization.service.OrganizationService;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/organizations")
public class OrganizationController {

        private final OrganizationService organizationService;

        public OrganizationController(OrganizationService organizationService) {
                this.organizationService = organizationService;
        }

        @PostMapping
        @PreAuthorize("hasAuthority('ROLE_ADMIN')")
        public ResponseEntity<ApiResponse<OrganizationResponse>> create(
                        @Valid @RequestBody OrganizationRequest request) {
                OrganizationResponse response = organizationService.create(request);

                return ResponseEntity.status(HttpStatus.CREATED)
                                .body(ApiResponse.success("Tạo tổ chức thành công", response));
        }

        @GetMapping
        @PreAuthorize("hasAuthority('ROLE_ADMIN')")
        public ApiResponse<PageResponse<OrganizationResponse>> findAll(
                        @RequestParam MultiValueMap<String, String> queryParameters) {
                String keyword = DiscoveryQuerySupport.singleValue(
                                queryParameters.get("keyword"),
                                "keyword");

                String status = DiscoveryQuerySupport.singleValue(
                                queryParameters.get("status"),
                                "status");

                return ApiResponse.success(
                                "Lấy danh sách tổ chức thành công",
                                organizationService.findAll(
                                                keyword,
                                                status,
                                                DiscoveryQuerySupport.fromRawParameters(
                                                                queryParameters.get("page"),
                                                                queryParameters.get("size"),
                                                                queryParameters.get("sort"))));
        }

        @GetMapping("/{id}")
        @PreAuthorize("hasAuthority('ROLE_ADMIN')")
        public ApiResponse<OrganizationResponse> findById(@PathVariable UUID id) {
                return ApiResponse.success(
                                "Lấy thông tin tổ chức thành công",
                                organizationService.findById(id));
        }

        @PutMapping("/{id}")
        @PreAuthorize("hasAuthority('ROLE_ADMIN')")
        public ApiResponse<OrganizationResponse> update(
                        @PathVariable UUID id,
                        @Valid @RequestBody OrganizationRequest request) {
                return ApiResponse.success(
                                "Cập nhật tổ chức thành công",
                                organizationService.update(id, request));
        }

        @PatchMapping("/{id}/status")
        @PreAuthorize("hasAuthority('ROLE_ADMIN')")
        public ApiResponse<OrganizationResponse> updateStatus(
                        @PathVariable UUID id,
                        @Valid @RequestBody StatusUpdateRequest request) {
                return ApiResponse.success(
                                "Cập nhật trạng thái tổ chức thành công",
                                organizationService.updateStatus(id, request));
        }

        @DeleteMapping("/{id}")
        @PreAuthorize("hasAuthority('ROLE_ADMIN')")
        public ResponseEntity<Void> deactivate(@PathVariable UUID id) {
                organizationService.deactivate(id);
                return ResponseEntity.noContent().build();
        }
}

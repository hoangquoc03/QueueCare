package org.example.queuecarebackend.organization.service;

import java.util.Locale;
import java.util.UUID;

import org.example.queuecarebackend.common.dto.StatusUpdateRequest;
import org.example.queuecarebackend.common.exception.DuplicateResourceException;
import org.example.queuecarebackend.common.exception.ResourceNotFoundException;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.common.response.PageResponse;
import org.example.queuecarebackend.identity.service.AuditService;
import org.example.queuecarebackend.identity.service.AuthorizationService;
import org.example.queuecarebackend.organization.dto.OrganizationRequest;
import org.example.queuecarebackend.organization.dto.OrganizationResponse;
import org.example.queuecarebackend.organization.entity.Organization;
import org.example.queuecarebackend.organization.repository.OrganizationRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OrganizationService {
    private final OrganizationRepository organizationRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public OrganizationService(OrganizationRepository organizationRepository,
            AuthorizationService authorizationService,
            AuditService auditService) {
        this.organizationRepository = organizationRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional
    public OrganizationResponse create(OrganizationRequest request) {
        authorizationService.requireSystemAdmin();
        String name = request.name().trim();
        String email = normalizeEmail(request.email());
        String phone = normalizeOptional(request.phone());
        ensureUnique(name, email, null);

        Organization organization = organizationRepository.save(new Organization(name, email, phone));
        audit("ORGANIZATION_CREATE", organization);
        return toResponse(organization);
    }

    @Transactional(readOnly = true)
    public PageResponse<OrganizationResponse> findAll(
            String keyword,
            String status,
            Pageable pageable) {
        RecordStatus recordStatus = null;

        if (status != null && !status.isBlank()) {
            try {
                recordStatus = RecordStatus.valueOf(
                        status.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Trạng thái tổ chức không hợp lệ. Chỉ chấp nhận ACTIVE hoặc INACTIVE.");
            }
        }

        return PageResponse.from(
                organizationRepository.findDiscoverable(
                        keyword,
                        recordStatus,
                        pageable),
                this::toResponse);
    }

    @Transactional(readOnly = true)
    public OrganizationResponse findById(UUID id) {
        Organization organization = getOrganization(id);
        if (organization.getStatus() != RecordStatus.ACTIVE) {
            throw new ResourceNotFoundException("Không tìm thấy tổ chức");
        }
        return toResponse(organization);
    }

    @Transactional
    public OrganizationResponse update(UUID id, OrganizationRequest request) {
        Organization organization = getOrganization(id);
        ensureScope(organization);
        String name = request.name().trim();
        String email = normalizeEmail(request.email());
        String phone = normalizeOptional(request.phone());
        ensureUnique(name, email, id);

        organization.update(name, email, phone);
        audit("ORGANIZATION_UPDATE", organization);
        return toResponse(organization);
    }

    @Transactional
    public OrganizationResponse updateStatus(UUID id, StatusUpdateRequest request) {
        Organization organization = getOrganization(id);
        ensureScope(organization);
        organization.changeStatus(request.status());
        audit("ORGANIZATION_STATUS_CHANGE", organization);
        return toResponse(organization);
    }

    @Transactional
    public void deactivate(UUID id) {
        Organization organization = getOrganization(id);
        ensureScope(organization);
        organization.changeStatus(RecordStatus.INACTIVE);
        audit("ORGANIZATION_DEACTIVATE", organization);
    }

    private void ensureUnique(String name, String email, UUID excludedId) {
        boolean duplicateName = excludedId == null
                ? organizationRepository.existsByNameIgnoreCase(name)
                : organizationRepository.existsByNameIgnoreCaseAndIdNot(name, excludedId);
        if (duplicateName) {
            throw new DuplicateResourceException("Tên tổ chức đã tồn tại");
        }

        if (email != null) {
            boolean duplicateEmail = excludedId == null
                    ? organizationRepository.existsByEmailIgnoreCase(email)
                    : organizationRepository.existsByEmailIgnoreCaseAndIdNot(email, excludedId);
            if (duplicateEmail) {
                throw new DuplicateResourceException("Email tổ chức đã được sử dụng");
            }
        }
    }

    private Organization getOrganization(UUID id) {
        return organizationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tổ chức"));
    }

    private void ensureScope(Organization organization) {
        authorizationService.ensureOrganizationScope(organization.getId());
    }

    private void audit(String action, Organization organization) {
        var actor = authorizationService.currentAccount();
        auditService.record(actor.getId(), action, "ORGANIZATION",
                organization.getId().toString(), "SUCCESS", organization.getId(), null);
    }

    private OrganizationResponse toResponse(Organization organization) {
        return new OrganizationResponse(
                organization.getId(),
                organization.getName(),
                organization.getEmail(),
                organization.getPhone(),
                organization.getStatus(),
                organization.getCreatedAt(),
                organization.getUpdatedAt());
    }

    private String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private String normalizeEmail(String value) {
        String normalized = normalizeOptional(value);
        return normalized == null ? null : normalized.toLowerCase(java.util.Locale.ROOT);
    }
}

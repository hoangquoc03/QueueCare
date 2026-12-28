package org.example.queuecarebackend.facility.service;

import org.example.queuecarebackend.common.dto.StatusUpdateRequest;
import org.example.queuecarebackend.common.exception.BusinessException;
import org.springframework.http.HttpStatus;
import org.example.queuecarebackend.common.exception.ResourceNotFoundException;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.common.response.PageResponse;
import org.example.queuecarebackend.facility.dto.FacilityRequest;
import org.example.queuecarebackend.facility.dto.FacilityResponse;
import org.example.queuecarebackend.facility.dto.FacilityStatusFilter;
import org.example.queuecarebackend.facility.entity.Facility;
import org.example.queuecarebackend.facility.repository.FacilityRepository;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AdminScope;
import org.example.queuecarebackend.organization.entity.Organization;
import org.example.queuecarebackend.organization.repository.OrganizationRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.example.queuecarebackend.identity.service.AuthorizationService;
import org.example.queuecarebackend.identity.service.AuditService;

import java.util.UUID;

@Service
public class FacilityService {
    private final FacilityRepository facilityRepository;
    private final OrganizationRepository organizationRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public FacilityService(
            FacilityRepository facilityRepository,
            OrganizationRepository organizationRepository,
            AuthorizationService authorizationService,
            AuditService auditService
    ) {
        this.facilityRepository = facilityRepository;
        this.organizationRepository = organizationRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional
    public FacilityResponse create(FacilityRequest request) {
        Organization organization = getOrganization(request.organizationId());
        ensureScope(organization.getId(), null);
        String name = request.name().trim();
        ensureUnique(organization.getId(), name, null);

        Facility facility = facilityRepository.save(new Facility(
                organization,
                name,
                request.address().trim(),
                normalizeOptional(request.email()),
                normalizeOptional(request.phone())
        ));
        audit("FACILITY_CREATE", facility);
        return toResponse(facility);
    }

    @Transactional(readOnly = true)
    public PageResponse<FacilityResponse> findAll(String keyword, String address, Pageable pageable) {
        return PageResponse.from(
                facilityRepository.findDiscoverable(keyword, address, pageable),
                this::toResponse
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<FacilityResponse> findByOrganization(
            UUID organizationId,
            String keyword,
            String address,
            Pageable pageable
    ) {
        getDiscoverableOrganization(organizationId);
        return PageResponse.from(
                facilityRepository.findDiscoverableByOrganizationId(
                        organizationId, keyword, address, pageable),
                this::toResponse
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<FacilityResponse> findForAdministration(
            String keyword,
            String address,
            UUID organizationId,
            FacilityStatusFilter status,
            Pageable pageable
    ) {
        Account account = authorizationService.currentAccount();
        UUID scopedOrganizationId = organizationId;
        UUID scopedFacilityId = null;

        if (account.getAdminScope() == AdminScope.SYSTEM) {
            authorizationService.ensureFacilityScope(organizationId, null);
        } else if (account.getAdminScope() == AdminScope.ORGANIZATION) {
            scopedOrganizationId = organizationId == null
                    ? account.getOrganizationId()
                    : organizationId;
            authorizationService.ensureFacilityScope(scopedOrganizationId, null);
        } else if (account.getAdminScope() == AdminScope.FACILITY) {
            scopedFacilityId = account.getFacilityId();
            authorizationService.ensureFacilityScope(
                    account.getOrganizationId(),
                    scopedFacilityId
            );
        } else {
            authorizationService.ensureFacilityScope(organizationId, null);
        }

        RecordStatus recordStatus = switch (status) {
            case ALL -> null;
            case ACTIVE -> RecordStatus.ACTIVE;
            case INACTIVE -> RecordStatus.INACTIVE;
        };

        return PageResponse.from(
                facilityRepository.findForAdministration(
                        scopedOrganizationId,
                        scopedFacilityId,
                        recordStatus,
                        keyword,
                        address,
                        pageable
                ),
                this::toResponse
        );
    }

    @Transactional(readOnly = true)
    public FacilityResponse findForAdministration(UUID id) {
        Facility facility = getFacility(id);
        ensureScope(facility.getOrganization().getId(), facility.getId());
        return toResponse(facility);
    }

    @Transactional(readOnly = true)
    public FacilityResponse findById(UUID id) {
        Facility facility = getFacility(id);
        if (facility.getStatus() != RecordStatus.ACTIVE) {
            throw new ResourceNotFoundException("Không tìm thấy cơ sở y tế");
        }
        if (facility.getOrganization() == null) {
            throw new ResourceNotFoundException("Không tìm thấy tổ chức");
        }
        getDiscoverableOrganization(facility.getOrganization().getId());
        return toResponse(facility);
    }

    @Transactional
    public FacilityResponse update(UUID id, FacilityRequest request) {
        Facility facility = getFacility(id);
        Organization organization = getOrganization(request.organizationId());
        UUID existingOrganizationId = facility.getOrganization().getId();
        ensureScope(existingOrganizationId, facility.getId());
        if (authorizationService.currentAccount().getAdminScope() == AdminScope.FACILITY) {
            if (!existingOrganizationId.equals(organization.getId())) {
                throw new BusinessException("Cơ sở nằm ngoài phạm vi quản lý", HttpStatus.FORBIDDEN);
            }
        } else {
            ensureScope(organization.getId(), null);
        }
        String name = request.name().trim();
        ensureUnique(organization.getId(), name, id);

        facility.update(
                organization,
                name,
                request.address().trim(),
                normalizeOptional(request.email()),
                normalizeOptional(request.phone())
        );
        audit("FACILITY_UPDATE", facility);
        return toResponse(facility);
    }

    @Transactional
    public FacilityResponse updateStatus(UUID id, StatusUpdateRequest request) {
        Facility facility = getFacility(id);
        ensureScope(facility.getOrganization().getId(), facility.getId());
        facility.changeStatus(request.status());
        audit("FACILITY_STATUS_CHANGE", facility);
        return toResponse(facility);
    }

    @Transactional
    public void deactivate(UUID id) {
        Facility facility = getFacility(id);
        ensureScope(facility.getOrganization().getId(), facility.getId());
        facility.changeStatus(RecordStatus.INACTIVE);
        audit("FACILITY_DEACTIVATE", facility);
    }

    private void ensureUnique(UUID organizationId, String name, UUID excludedId) {
        boolean duplicate = excludedId == null
                ? facilityRepository.existsByOrganizationIdAndNameIgnoreCase(organizationId, name)
                : facilityRepository.existsByOrganizationIdAndNameIgnoreCaseAndIdNot(
                        organizationId,
                        name,
                        excludedId
                );
        if (duplicate) {
            throw new BusinessException("Tên cơ sở đã tồn tại trong tổ chức", HttpStatus.CONFLICT);
        }
    }

    private Organization getOrganization(UUID id) {
        return organizationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tổ chức"));
    }

    private Organization getDiscoverableOrganization(UUID id) {
        Organization organization = getOrganization(id);
        if (organization.getStatus() != RecordStatus.ACTIVE) {
            throw new ResourceNotFoundException("Không tìm thấy tổ chức");
        }
        return organization;
    }

    private Facility getFacility(UUID id) {
        return facilityRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cơ sở y tế"));
    }

    private void ensureScope(UUID organizationId, UUID facilityId) {
        authorizationService.ensureFacilityScope(organizationId, facilityId);
    }

    private void audit(String action, Facility facility) {
        var actor = authorizationService.currentAccount();
        auditService.record(actor.getId(), action, "FACILITY",
                facility.getId().toString(), "SUCCESS",
                facility.getOrganization().getId(), facility.getId());
    }

    private FacilityResponse toResponse(Facility facility) {
        return new FacilityResponse(
                facility.getId(),
                facility.getOrganization().getId(),
                facility.getName(),
                facility.getAddress(),
                facility.getEmail(),
                facility.getPhone(),
                facility.getStatus(),
                facility.getCreatedAt(),
                facility.getUpdatedAt()
        );
    }

    private String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}

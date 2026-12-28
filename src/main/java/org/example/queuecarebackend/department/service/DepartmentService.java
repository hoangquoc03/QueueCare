package org.example.queuecarebackend.department.service;

import org.example.queuecarebackend.common.dto.StatusUpdateRequest;
import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.common.exception.ResourceNotFoundException;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.common.response.PageResponse;
import org.example.queuecarebackend.department.dto.DepartmentRequest;
import org.example.queuecarebackend.department.dto.DepartmentResponse;
import org.example.queuecarebackend.department.dto.DepartmentStatusFilter;
import org.example.queuecarebackend.department.entity.Department;
import org.example.queuecarebackend.department.repository.DepartmentRepository;
import org.example.queuecarebackend.facility.entity.Facility;
import org.example.queuecarebackend.facility.repository.FacilityRepository;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AdminScope;
import org.example.queuecarebackend.organization.entity.Organization;
import org.example.queuecarebackend.organization.repository.OrganizationRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.example.queuecarebackend.identity.service.AuthorizationService;
import org.example.queuecarebackend.identity.service.AuditService;

import java.util.UUID;

@Service
public class DepartmentService {
    private final DepartmentRepository departmentRepository;
    private final FacilityRepository facilityRepository;
    private final OrganizationRepository organizationRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public DepartmentService(
            DepartmentRepository departmentRepository,
            FacilityRepository facilityRepository,
            OrganizationRepository organizationRepository,
            AuthorizationService authorizationService,
            AuditService auditService
    ) {
        this.departmentRepository = departmentRepository;
        this.facilityRepository = facilityRepository;
        this.organizationRepository = organizationRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional
    public DepartmentResponse create(DepartmentRequest request) {
        Facility facility = getFacility(request.facilityId());
        ensureScope(facility);
        String name = request.name().trim();
        ensureUnique(facility.getId(), name, null);

        Department department = departmentRepository.save(new Department(
                facility,
                name,
                normalizeOptional(request.description())
        ));
        audit("DEPARTMENT_CREATE", department);
        return toResponse(department);
    }

    @Transactional(readOnly = true)
    public PageResponse<DepartmentResponse> findAll(String keyword, Pageable pageable) {
        return PageResponse.from(
                departmentRepository.findDiscoverable(keyword, pageable),
                this::toResponse
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<DepartmentResponse> findByFacility(
            UUID facilityId,
            String keyword,
            Pageable pageable
    ) {
        getDiscoverableFacility(facilityId);
        return PageResponse.from(
                departmentRepository.findDiscoverableByFacilityId(facilityId, keyword, pageable),
                this::toResponse
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<DepartmentResponse> findForAdministration(
            String keyword,
            UUID facilityId,
            DepartmentStatusFilter status,
            Pageable pageable
    ) {
        Account account = authorizationService.currentAccount();
        UUID organizationScopeId = null;
        UUID facilityScopeId = null;

        if (account.getAdminScope() == AdminScope.SYSTEM) {
            authorizationService.ensureFacilityScope(null, null);
        } else if (account.getAdminScope() == AdminScope.ORGANIZATION) {
            organizationScopeId = account.getOrganizationId();
            authorizationService.ensureFacilityScope(organizationScopeId, null);
        } else if (account.getAdminScope() == AdminScope.FACILITY) {
            facilityScopeId = account.getFacilityId();
            authorizationService.ensureFacilityScope(
                    account.getOrganizationId(),
                    facilityScopeId
            );
        } else {
            authorizationService.ensureFacilityScope(null, null);
        }

        if (facilityId != null) {
            getFacilityForAdministration(facilityId);
        }

        DepartmentStatusFilter statusFilter =
                status == null ? DepartmentStatusFilter.ALL : status;
        RecordStatus recordStatus = switch (statusFilter) {
            case ALL -> null;
            case ACTIVE -> RecordStatus.ACTIVE;
            case INACTIVE -> RecordStatus.INACTIVE;
        };

        return PageResponse.from(
                departmentRepository.findForAdministration(
                        organizationScopeId,
                        facilityScopeId,
                        facilityId,
                        recordStatus,
                        keyword,
                        pageable
                ),
                this::toResponse
        );
    }

    @Transactional(readOnly = true)
    public DepartmentResponse findForAdministration(UUID id) {
        Department department = getDepartment(id);
        if (department.getFacility() == null) {
            throw new ResourceNotFoundException("Không tìm thấy cơ sở y tế");
        }

        getFacilityForAdministration(department.getFacility().getId());
        return toResponse(department);
    }

    @Transactional(readOnly = true)
    public DepartmentResponse findById(UUID id) {
        Department department = getDepartment(id);
        if (department.getStatus() != RecordStatus.ACTIVE) {
            throw new ResourceNotFoundException("Không tìm thấy khoa/phòng");
        }
        if (department.getFacility() == null) {
            throw new ResourceNotFoundException("Không tìm thấy cơ sở y tế");
        }
        getDiscoverableFacility(department.getFacility().getId());
        return toResponse(department);
    }

    @Transactional
    public DepartmentResponse update(UUID id, DepartmentRequest request) {
        Department department = getDepartment(id);
        Facility facility = getFacility(request.facilityId());
        ensureScope(department.getFacility());
        ensureScope(facility);
        String name = request.name().trim();
        ensureUnique(facility.getId(), name, id);

        department.update(facility, name, normalizeOptional(request.description()));
        audit("DEPARTMENT_UPDATE", department);
        return toResponse(department);
    }

    @Transactional
    public DepartmentResponse updateStatus(UUID id, StatusUpdateRequest request) {
        Department department = getDepartment(id);
        ensureScope(department.getFacility());
        department.changeStatus(request.status());
        audit("DEPARTMENT_STATUS_CHANGE", department);
        return toResponse(department);
    }

    @Transactional
    public void deactivate(UUID id) {
        Department department = getDepartment(id);
        ensureScope(department.getFacility());
        department.changeStatus(RecordStatus.INACTIVE);
        audit("DEPARTMENT_DEACTIVATE", department);
    }

    private void ensureUnique(UUID facilityId, String name, UUID excludedId) {
        boolean duplicate = excludedId == null
                ? departmentRepository.existsByFacilityIdAndNameIgnoreCase(facilityId, name)
                : departmentRepository.existsByFacilityIdAndNameIgnoreCaseAndIdNot(
                        facilityId,
                        name,
                        excludedId
                );
        if (duplicate) {
            throw new BusinessException("Tên khoa/phòng đã tồn tại tại cơ sở", HttpStatus.CONFLICT);
        }
    }

    private Facility getFacility(UUID id) {
        return facilityRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cơ sở y tế"));
    }

    private Facility getFacilityForAdministration(UUID id) {
        Facility facility = getFacility(id);
        if (facility.getOrganization() == null) {
            throw new ResourceNotFoundException("Không tìm thấy tổ chức");
        }

        ensureScope(facility);
        organizationRepository.findById(facility.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tổ chức"));
        return facility;
    }

    private Facility getDiscoverableFacility(UUID id) {
        Facility facility = getFacility(id);
        if (facility.getStatus() != RecordStatus.ACTIVE || facility.getOrganization() == null) {
            throw new ResourceNotFoundException("Không tìm thấy cơ sở y tế");
        }
        Organization organization = organizationRepository.findById(facility.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tổ chức"));
        if (organization.getStatus() != RecordStatus.ACTIVE) {
            throw new ResourceNotFoundException("Không tìm thấy tổ chức");
        }
        return facility;
    }

    private Department getDepartment(UUID id) {
        return departmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khoa/phòng"));
    }

    private void ensureScope(Facility facility) {
        authorizationService.ensureFacilityScope(
                facility.getOrganization().getId(), facility.getId());
    }

    private void audit(String action, Department department) {
        var actor = authorizationService.currentAccount();
        auditService.record(actor.getId(), action, "DEPARTMENT",
                department.getId().toString(), "SUCCESS",
                department.getFacility().getOrganization().getId(),
                department.getFacility().getId());
    }

    private DepartmentResponse toResponse(Department department) {
        return new DepartmentResponse(
                department.getId(),
                department.getFacility().getId(),
                department.getName(),
                department.getDescription(),
                department.getStatus(),
                department.getCreatedAt(),
                department.getUpdatedAt()
        );
    }

    private String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}

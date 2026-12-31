package org.example.queuecarebackend.specialty.service;

import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.common.exception.ResourceNotFoundException;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.common.response.PageResponse;
import org.example.queuecarebackend.doctor.dto.SpecialtyRequest;
import org.example.queuecarebackend.doctor.dto.SpecialtyResponse;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.service.AuditService;
import org.example.queuecarebackend.identity.service.AuthorizationService;
import org.example.queuecarebackend.specialty.entity.Specialty;
import org.example.queuecarebackend.specialty.repository.SpecialtyRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class SpecialtyManagementService {
    private final SpecialtyRepository specialtyRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public SpecialtyManagementService(
            SpecialtyRepository specialtyRepository,
            AuthorizationService authorizationService,
            AuditService auditService
    ) {
        this.specialtyRepository = specialtyRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<SpecialtyResponse> list(RecordStatus status, boolean admin, Pageable pageable) {
        if (admin) {
            authorizationService.requireAdmin();
        }
        Page<Specialty> page = status == null
                ? specialtyRepository.findAll(pageable)
                : specialtyRepository.findAllByStatus(status, pageable);
        return PageResponse.from(page, this::toResponse);
    }

    @Transactional(readOnly = true)
    public PageResponse<SpecialtyResponse> listPublic(String keyword, Pageable pageable) {
        return PageResponse.from(specialtyRepository.findDiscoverable(keyword, pageable), this::toResponse);
    }

    @Transactional
    public SpecialtyResponse create(SpecialtyRequest request) {
        authorizationService.requireSystemAdmin();
        ensureUnique(request.code(), null);
        Specialty specialty = specialtyRepository.save(new Specialty(
                request.code().trim(), request.name().trim(), request.description()
        ));
        recordAudit("SPECIALTY_CREATE", specialty);
        return toResponse(specialty);
    }

    @Transactional
    public SpecialtyResponse update(UUID id, SpecialtyRequest request) {
        authorizationService.requireSystemAdmin();
        Specialty specialty = get(id);
        ensureUnique(request.code(), id);
        specialty.update(request.code().trim(), request.name().trim(), request.description());
        recordAudit("SPECIALTY_UPDATE", specialty);
        return toResponse(specialty);
    }

    @Transactional
    public SpecialtyResponse changeStatus(UUID id, RecordStatus status) {
        authorizationService.requireSystemAdmin();
        Specialty specialty = get(id);
        if (specialty.getStatus() != status) {
            specialty.changeStatus(status);
            recordAudit(status == RecordStatus.ACTIVE ? "SPECIALTY_ACTIVATE" : "SPECIALTY_DEACTIVATE", specialty);
        }
        return toResponse(specialty);
    }

    private void ensureUnique(String code, UUID exceptId) {
        boolean exists = exceptId == null
                ? specialtyRepository.existsByCodeIgnoreCase(code.trim())
                : specialtyRepository.existsByCodeIgnoreCaseAndIdNot(code.trim(), exceptId);
        if (exists) {
            throw new BusinessException("Mã chuyên khoa đã tồn tại", HttpStatus.CONFLICT);
        }
    }

    private Specialty get(UUID id) {
        return specialtyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chuyên khoa"));
    }

    private SpecialtyResponse toResponse(Specialty specialty) {
        return new SpecialtyResponse(
                specialty.getId(),
                specialty.getCode(),
                specialty.getName(),
                specialty.getDescription(),
                specialty.getStatus(),
                specialty.getCreatedAt(),
                specialty.getUpdatedAt()
        );
    }

    private void recordAudit(String action, Specialty specialty) {
        Account actor = authorizationService.currentAccount();
        auditService.record(actor.getId(), action, "SPECIALTY", specialty.getId().toString(),
                "SUCCESS", actor.getOrganizationId(), actor.getFacilityId());
    }
}

package org.example.queuecarebackend.medicalservice.service;

import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.common.exception.ResourceNotFoundException;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.common.response.PageResponse;
import org.example.queuecarebackend.medicalservice.dto.MedicalServiceRequest;
import org.example.queuecarebackend.medicalservice.dto.MedicalServiceResponse;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.service.AuditService;
import org.example.queuecarebackend.identity.service.AuthorizationService;
import org.example.queuecarebackend.medicalservice.entity.MedicalService;
import org.example.queuecarebackend.medicalservice.repository.MedicalServiceRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class MedicalServiceManagementService {
    private final MedicalServiceRepository serviceRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public MedicalServiceManagementService(
            MedicalServiceRepository serviceRepository,
            AuthorizationService authorizationService,
            AuditService auditService
    ) {
        this.serviceRepository = serviceRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<MedicalServiceResponse> list(RecordStatus status, boolean admin, Pageable pageable) {
        if (admin) {
            authorizationService.requireAdmin();
        }
        Page<MedicalService> page = status == null
                ? serviceRepository.findAll(pageable)
                : serviceRepository.findAllByStatus(status, pageable);
        return PageResponse.from(page, this::toResponse);
    }

    @Transactional(readOnly = true)
    public PageResponse<MedicalServiceResponse> listPublic(String keyword, Pageable pageable) {
        return PageResponse.from(serviceRepository.findDiscoverable(keyword, pageable), this::toResponse);
    }

    @Transactional
    public MedicalServiceResponse create(MedicalServiceRequest request) {
        authorizationService.requireSystemAdmin();
        ensureUnique(request.code(), null);
        MedicalService service = serviceRepository.save(new MedicalService(
                request.code().trim(), request.name().trim(), request.description(),
                request.durationMinutes(), request.basePrice()
        ));
        recordAudit("MEDICAL_SERVICE_CREATE", service);
        return toResponse(service);
    }

    @Transactional
    public MedicalServiceResponse update(UUID id, MedicalServiceRequest request) {
        authorizationService.requireSystemAdmin();
        MedicalService service = get(id);
        ensureUnique(request.code(), id);
        service.update(request.code().trim(), request.name().trim(), request.description(),
                request.durationMinutes(), request.basePrice());
        recordAudit("MEDICAL_SERVICE_UPDATE", service);
        return toResponse(service);
    }

    @Transactional
    public MedicalServiceResponse changeStatus(UUID id, RecordStatus status) {
        authorizationService.requireSystemAdmin();
        MedicalService service = get(id);
        if (service.getStatus() != status) {
            service.changeStatus(status);
            recordAudit(status == RecordStatus.ACTIVE
                    ? "MEDICAL_SERVICE_ACTIVATE"
                    : "MEDICAL_SERVICE_DEACTIVATE", service);
        }
        return toResponse(service);
    }

    private void ensureUnique(String code, UUID exceptId) {
        boolean exists = exceptId == null
                ? serviceRepository.existsByCodeIgnoreCase(code.trim())
                : serviceRepository.existsByCodeIgnoreCaseAndIdNot(code.trim(), exceptId);
        if (exists) {
            throw new BusinessException("Mã dịch vụ đã tồn tại", HttpStatus.CONFLICT);
        }
    }

    private MedicalService get(UUID id) {
        return serviceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy dịch vụ"));
    }

    private MedicalServiceResponse toResponse(MedicalService service) {
        return new MedicalServiceResponse(
                service.getId(), service.getCode(), service.getName(), service.getDescription(),
                service.getDurationMinutes(), service.getBasePrice(), service.getStatus(),
                service.getCreatedAt(), service.getUpdatedAt()
        );
    }

    private void recordAudit(String action, MedicalService service) {
        Account actor = authorizationService.currentAccount();
        auditService.record(actor.getId(), action, "MEDICAL_SERVICE", service.getId().toString(),
                "SUCCESS", actor.getOrganizationId(), actor.getFacilityId());
    }
}

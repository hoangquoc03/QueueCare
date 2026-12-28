package org.example.queuecarebackend.facilityservice.service;

import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.common.exception.ResourceNotFoundException;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.facility.entity.Facility;
import org.example.queuecarebackend.facility.repository.FacilityRepository;
import org.example.queuecarebackend.facilityservice.dto.FacilityServiceRequest;
import org.example.queuecarebackend.facilityservice.dto.FacilityServiceResponse;
import org.example.queuecarebackend.facilityservice.entity.FacilityService;
import org.example.queuecarebackend.facilityservice.repository.FacilityServiceRepository;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.service.AuditService;
import org.example.queuecarebackend.identity.service.AuthorizationService;
import org.example.queuecarebackend.medicalservice.entity.MedicalService;
import org.example.queuecarebackend.medicalservice.repository.MedicalServiceRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class FacilityServiceManagementService {
    private final FacilityServiceRepository facilityServiceRepository;
    private final FacilityRepository facilityRepository;
    private final MedicalServiceRepository medicalServiceRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public FacilityServiceManagementService(
            FacilityServiceRepository facilityServiceRepository,
            FacilityRepository facilityRepository,
            MedicalServiceRepository medicalServiceRepository,
            AuthorizationService authorizationService,
            AuditService auditService
    ) {
        this.facilityServiceRepository = facilityServiceRepository;
        this.facilityRepository = facilityRepository;
        this.medicalServiceRepository = medicalServiceRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<FacilityServiceResponse> list(UUID facilityId, RecordStatus status) {
        Facility facility = getFacility(facilityId);
        ensureScope(facility);
        List<FacilityService> services = status == null
                ? facilityServiceRepository.findAllByFacilityId(facilityId)
                : facilityServiceRepository.findAllByFacilityIdAndStatus(facilityId, status);
        return services.stream().map(this::toResponse).toList();
    }

    @Transactional
    public FacilityServiceResponse create(UUID facilityId, FacilityServiceRequest request) {
        Account actor = requireScopedFacility(facilityId);
        Facility facility = getFacility(facilityId);
        if (facility.getStatus() != RecordStatus.ACTIVE) {
            throw new BusinessException("Không thể thêm dịch vụ vào cơ sở đã ngừng hoạt động",
                    HttpStatus.CONFLICT);
        }
        MedicalService service = medicalServiceRepository.findById(request.serviceId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy dịch vụ"));
        if (service.getStatus() != RecordStatus.ACTIVE) {
            throw new BusinessException("Dịch vụ đã ngừng hoạt động", HttpStatus.CONFLICT);
        }
        if (facilityServiceRepository.existsByFacilityIdAndServiceId(facilityId, service.getId())) {
            throw new BusinessException("Dịch vụ đã được cấu hình cho cơ sở", HttpStatus.CONFLICT);
        }
        FacilityService result = facilityServiceRepository.save(
                new FacilityService(facility, service, request.price())
        );
        recordAudit(actor, "FACILITY_SERVICE_CREATE", result);
        return toResponse(result);
    }

    @Transactional
    public FacilityServiceResponse update(UUID facilityId, UUID id, FacilityServiceRequest request) {
        Account actor = requireScopedFacility(facilityId);
        FacilityService facilityService = getFacilityService(facilityId, id);
        if (!facilityService.getService().getId().equals(request.serviceId())) {
            throw new BusinessException("Không hỗ trợ thay đổi dịch vụ của cấu hình hiện có",
                    HttpStatus.BAD_REQUEST);
        }
        facilityService.update(request.price());
        recordAudit(actor, "FACILITY_SERVICE_UPDATE", facilityService);
        return toResponse(facilityService);
    }

    @Transactional
    public FacilityServiceResponse changeStatus(UUID facilityId, UUID id, RecordStatus status) {
        Account actor = requireScopedFacility(facilityId);
        FacilityService facilityService = getFacilityService(facilityId, id);
        if (status == RecordStatus.ACTIVE
                && (facilityService.getFacility().getStatus() != RecordStatus.ACTIVE
                || facilityService.getService().getStatus() != RecordStatus.ACTIVE)) {
            throw new BusinessException("Không thể kích hoạt dịch vụ khi cơ sở hoặc dịch vụ đã ngừng hoạt động",
                    HttpStatus.CONFLICT);
        }
        if (facilityService.getStatus() != status) {
            facilityService.changeStatus(status);
            recordAudit(actor, status == RecordStatus.ACTIVE
                    ? "FACILITY_SERVICE_ACTIVATE"
                    : "FACILITY_SERVICE_DEACTIVATE", facilityService);
        }
        return toResponse(facilityService);
    }

    private Account requireScopedFacility(UUID facilityId) {
        Facility facility = getFacility(facilityId);
        ensureScope(facility);
        return authorizationService.currentAccount();
    }

    private void ensureScope(Facility facility) {
        authorizationService.ensureFacilityScope(
                facility.getOrganization().getId(),
                facility.getId()
        );
    }

    private Facility getFacility(UUID id) {
        return facilityRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cơ sở y tế"));
    }

    private FacilityService getFacilityService(UUID facilityId, UUID id) {
        return facilityServiceRepository.findByIdAndFacilityId(id, facilityId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy dịch vụ tại cơ sở"));
    }

    private FacilityServiceResponse toResponse(FacilityService relation) {
        return new FacilityServiceResponse(
                relation.getId(),
                relation.getFacility().getId(),
                relation.getService().getId(),
                relation.getService().getCode(),
                relation.getService().getName(),
                relation.getPrice(),
                relation.getService().getBasePrice(),
                relation.getStatus(),
                relation.getCreatedAt(),
                relation.getUpdatedAt()
        );
    }

    private void recordAudit(Account actor, String action, FacilityService relation) {
        auditService.record(actor.getId(), action, "FACILITY_SERVICE", relation.getId().toString(),
                "SUCCESS", relation.getFacility().getOrganization().getId(), relation.getFacility().getId());
    }
}

package org.example.queuecarebackend.doctor.service;

import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.common.exception.ResourceNotFoundException;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.doctor.dto.DoctorServiceResponse;
import org.example.queuecarebackend.doctor.entity.Doctor;
import org.example.queuecarebackend.doctor.entity.DoctorFacility;
import org.example.queuecarebackend.doctor.entity.DoctorService;
import org.example.queuecarebackend.doctor.repository.DoctorFacilityRepository;
import org.example.queuecarebackend.doctor.repository.DoctorRepository;
import org.example.queuecarebackend.doctor.repository.DoctorServiceRepository;
import org.example.queuecarebackend.facility.entity.Facility;
import org.example.queuecarebackend.facilityservice.entity.FacilityService;
import org.example.queuecarebackend.facilityservice.repository.FacilityServiceRepository;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.entity.AdminScope;
import org.example.queuecarebackend.identity.service.AuditService;
import org.example.queuecarebackend.identity.service.AuthorizationService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class DoctorServiceManagementService {
    private final DoctorRepository doctorRepository;
    private final DoctorFacilityRepository doctorFacilityRepository;
    private final DoctorServiceRepository doctorServiceRepository;
    private final FacilityServiceRepository facilityServiceRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public DoctorServiceManagementService(
            DoctorRepository doctorRepository,
            DoctorFacilityRepository doctorFacilityRepository,
            DoctorServiceRepository doctorServiceRepository,
            FacilityServiceRepository facilityServiceRepository,
            AuthorizationService authorizationService,
            AuditService auditService
    ) {
        this.doctorRepository = doctorRepository;
        this.doctorFacilityRepository = doctorFacilityRepository;
        this.doctorServiceRepository = doctorServiceRepository;
        this.facilityServiceRepository = facilityServiceRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<DoctorServiceResponse> list(UUID doctorId) {
        authorizationService.requireAdmin();
        Doctor doctor = getDoctor(doctorId);
        ensureDoctorScope(doctor);
        return doctorServiceRepository.findAllByDoctorId(doctorId).stream()
                .filter(relation -> inCurrentScope(relation.getFacilityService().getFacility()))
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public DoctorServiceResponse add(UUID doctorId, UUID facilityServiceId) {
        Account actor = authorizationService.currentAccount();
        authorizationService.requireAdmin();
        Doctor doctor = getDoctor(doctorId);
        ensureDoctorScope(doctor);
        if (doctor.getStatus() != RecordStatus.ACTIVE) {
            throw new BusinessException("Không thể gán dịch vụ cho bác sĩ đã ngừng hoạt động",
                    HttpStatus.CONFLICT);
        }
        FacilityService facilityService = facilityServiceRepository.findById(facilityServiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy dịch vụ tại cơ sở"));
        ensureFacilityScope(facilityService.getFacility());
        if (facilityService.getStatus() != RecordStatus.ACTIVE
                || facilityService.getFacility().getStatus() != RecordStatus.ACTIVE
                || facilityService.getService().getStatus() != RecordStatus.ACTIVE) {
            throw new BusinessException("Dịch vụ hoặc cơ sở không hoạt động", HttpStatus.CONFLICT);
        }
        if (!doctorFacilityRepository.existsByDoctorIdAndFacilityIdAndStatus(
                doctorId, facilityService.getFacility().getId(), RecordStatus.ACTIVE)) {
            throw new BusinessException("Bác sĩ chưa được phân công tại cơ sở của dịch vụ",
                    HttpStatus.BAD_REQUEST);
        }
        if (doctorServiceRepository.existsByDoctorIdAndFacilityServiceId(doctorId, facilityServiceId)) {
            throw new BusinessException("Dịch vụ đã được gán cho bác sĩ", HttpStatus.CONFLICT);
        }
        DoctorService relation = doctorServiceRepository.save(new DoctorService(doctor, facilityService));
        recordAudit(actor, "DOCTOR_SERVICE_CREATE", relation);
        return toResponse(relation);
    }

    @Transactional
    public DoctorServiceResponse changeStatus(UUID doctorId, UUID relationId, RecordStatus status) {
        Account actor = authorizationService.currentAccount();
        authorizationService.requireAdmin();
        Doctor doctor = getDoctor(doctorId);
        ensureDoctorScope(doctor);
        DoctorService relation = doctorServiceRepository.findByIdAndDoctorId(relationId, doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy dịch vụ của bác sĩ"));
        Facility facility = relation.getFacilityService().getFacility();
        ensureFacilityScope(facility);
        if (status == RecordStatus.ACTIVE
                && (doctor.getStatus() != RecordStatus.ACTIVE
                || relation.getFacilityService().getStatus() != RecordStatus.ACTIVE
                || facility.getStatus() != RecordStatus.ACTIVE
                || relation.getFacilityService().getService().getStatus() != RecordStatus.ACTIVE
                || !doctorFacilityRepository.existsByDoctorIdAndFacilityIdAndStatus(
                doctorId, facility.getId(), RecordStatus.ACTIVE))) {
            throw new BusinessException("Không thể kích hoạt dịch vụ trong trạng thái hiện tại",
                    HttpStatus.CONFLICT);
        }
        if (relation.getStatus() != status) {
            relation.changeStatus(status);
            recordAudit(actor, status == RecordStatus.ACTIVE
                    ? "DOCTOR_SERVICE_ACTIVATE"
                    : "DOCTOR_SERVICE_DEACTIVATE", relation);
        }
        return toResponse(relation);
    }

    @Transactional(readOnly = true)
    public List<DoctorServiceResponse> listForCurrentDoctor() {
        Account account = authorizationService.currentAccount();
        if (!account.getRoles().contains(AccountRole.ROLE_DOCTOR)) {
            throw new BusinessException("Tài khoản không có vai trò bác sĩ", HttpStatus.FORBIDDEN);
        }
        Doctor doctor = doctorRepository.findByAccountId(account.getId())
                .filter(item -> item.getStatus() == RecordStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ bác sĩ hoạt động"));
        return doctorServiceRepository.findAllByDoctorAccountIdAndStatus(account.getId(), RecordStatus.ACTIVE)
                .stream()
                .filter(relation -> relation.getDoctor().getId().equals(doctor.getId()))
                .filter(relation -> relation.getFacilityService().getStatus() == RecordStatus.ACTIVE)
                .filter(relation -> relation.getFacilityService().getFacility().getStatus() == RecordStatus.ACTIVE)
                .filter(relation -> relation.getFacilityService().getService().getStatus() == RecordStatus.ACTIVE)
                .filter(relation -> doctorFacilityRepository.existsByDoctorIdAndFacilityIdAndStatus(
                        relation.getDoctor().getId(),
                        relation.getFacilityService().getFacility().getId(),
                        RecordStatus.ACTIVE
                ))
                .map(this::toResponse)
                .toList();
    }

    private void ensureDoctorScope(Doctor doctor) {
        Account actor = authorizationService.currentAccount();
        if (actor.getAdminScope() == null) {
            throw new BusinessException("Không có quyền truy cập hồ sơ bác sĩ", HttpStatus.FORBIDDEN);
        }
        boolean allowed = switch (actor.getAdminScope()) {
            case SYSTEM -> true;
            case ORGANIZATION -> actor.getOrganizationId() != null
                    && doctorFacilityRepository.existsByDoctorIdAndFacilityOrganizationId(
                    doctor.getId(), actor.getOrganizationId()
            );
            case FACILITY -> actor.getFacilityId() != null
                    && doctorFacilityRepository.existsByDoctorIdAndFacilityId(
                    doctor.getId(), actor.getFacilityId()
            );
        };
        if (!allowed) {
            throw new BusinessException("Không có quyền truy cập hồ sơ bác sĩ", HttpStatus.FORBIDDEN);
        }
    }

    private void ensureFacilityScope(Facility facility) {
        authorizationService.ensureFacilityScope(
                facility.getOrganization().getId(), facility.getId()
        );
    }

    private boolean inCurrentScope(Facility facility) {
        Account actor = authorizationService.currentAccount();
        if (actor.getAdminScope() == null) {
            throw new BusinessException("Không có quyền truy cập cơ sở", HttpStatus.FORBIDDEN);
        }
        return switch (actor.getAdminScope()) {
            case SYSTEM -> true;
            case ORGANIZATION -> actor.getOrganizationId() != null
                    && actor.getOrganizationId().equals(facility.getOrganization().getId());
            case FACILITY -> actor.getFacilityId() != null
                    && actor.getFacilityId().equals(facility.getId());
        };
    }

    private Doctor getDoctor(UUID id) {
        return doctorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ bác sĩ"));
    }

    private DoctorServiceResponse toResponse(DoctorService relation) {
        FacilityService facilityService = relation.getFacilityService();
        Facility facility = facilityService.getFacility();
        return new DoctorServiceResponse(
                relation.getId(),
                relation.getDoctor().getId(),
                facilityService.getId(),
                facility.getId(),
                facility.getName(),
                facilityService.getService().getId(),
                facilityService.getService().getName(),
                facilityService.getPrice(),
                relation.getStatus(),
                relation.getCreatedAt(),
                relation.getUpdatedAt()
        );
    }

    private void recordAudit(Account actor, String action, DoctorService relation) {
        Facility facility = relation.getFacilityService().getFacility();
        auditService.record(actor.getId(), action, "DOCTOR_SERVICE", relation.getId().toString(),
                "SUCCESS", facility.getOrganization().getId(), facility.getId());
    }
}

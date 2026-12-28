package org.example.queuecarebackend.doctor.service;

import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.common.exception.ResourceNotFoundException;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.common.response.PageResponse;
import org.example.queuecarebackend.department.entity.Department;
import org.example.queuecarebackend.department.repository.DepartmentRepository;
import org.example.queuecarebackend.doctor.dto.DoctorCreateRequest;
import org.example.queuecarebackend.doctor.dto.DoctorFacilityInput;
import org.example.queuecarebackend.doctor.dto.DoctorFacilityResponse;
import org.example.queuecarebackend.doctor.dto.DoctorResponse;
import org.example.queuecarebackend.doctor.dto.DoctorSpecialtyResponse;
import org.example.queuecarebackend.doctor.dto.DoctorUpdateRequest;
import org.example.queuecarebackend.doctor.entity.Doctor;
import org.example.queuecarebackend.doctor.entity.DoctorFacility;
import org.example.queuecarebackend.doctor.entity.DoctorSpecialty;
import org.example.queuecarebackend.doctor.repository.DoctorFacilityRepository;
import org.example.queuecarebackend.doctor.repository.DoctorRepository;
import org.example.queuecarebackend.doctor.repository.DoctorSpecialtyRepository;
import org.example.queuecarebackend.facility.entity.Facility;
import org.example.queuecarebackend.facility.repository.FacilityRepository;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.entity.AdminScope;
import org.example.queuecarebackend.identity.entity.AccountStatus;
import org.example.queuecarebackend.identity.repository.AccountRepository;
import org.example.queuecarebackend.identity.service.AuditService;
import org.example.queuecarebackend.identity.service.AuthorizationService;
import org.example.queuecarebackend.specialty.entity.Specialty;
import org.example.queuecarebackend.specialty.repository.SpecialtyRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class DoctorManagementService {
    private final DoctorRepository doctorRepository;
    private final DoctorSpecialtyRepository doctorSpecialtyRepository;
    private final DoctorFacilityRepository doctorFacilityRepository;
    private final SpecialtyRepository specialtyRepository;
    private final FacilityRepository facilityRepository;
    private final DepartmentRepository departmentRepository;
    private final AccountRepository accountRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public DoctorManagementService(
            DoctorRepository doctorRepository,
            DoctorSpecialtyRepository doctorSpecialtyRepository,
            DoctorFacilityRepository doctorFacilityRepository,
            SpecialtyRepository specialtyRepository,
            FacilityRepository facilityRepository,
            DepartmentRepository departmentRepository,
            AccountRepository accountRepository,
            AuthorizationService authorizationService,
            AuditService auditService
    ) {
        this.doctorRepository = doctorRepository;
        this.doctorSpecialtyRepository = doctorSpecialtyRepository;
        this.doctorFacilityRepository = doctorFacilityRepository;
        this.specialtyRepository = specialtyRepository;
        this.facilityRepository = facilityRepository;
        this.departmentRepository = departmentRepository;
        this.accountRepository = accountRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional
    public DoctorResponse create(DoctorCreateRequest request) {
        authorizationService.requireAdmin();
        Account actor = authorizationService.currentAccount();
        String doctorCode = request.doctorCode().trim();
        if (doctorRepository.existsByDoctorCodeIgnoreCase(doctorCode)) {
            throw new BusinessException("Mã bác sĩ đã tồn tại", HttpStatus.CONFLICT);
        }

        Doctor doctor = doctorRepository.save(new Doctor(
                doctorCode,
                request.fullName().trim(),
                request.dateOfBirth(),
                request.gender(),
                request.email(),
                request.phone(),
                request.avatarUrl(),
                request.licenseNumber(),
                request.qualification(),
                request.experienceYears(),
                request.biography()
        ));
        replaceSpecialties(doctor, request.specialtyIds(), request.primarySpecialtyId());

        List<DoctorFacilityInput> assignments = request.assignments() == null
                ? List.of()
                : request.assignments();
        if (actor.getAdminScope() != AdminScope.SYSTEM && assignments.isEmpty()) {
            throw new BusinessException(
                    "Cần phân công bác sĩ tới ít nhất một cơ sở thuộc phạm vi quản lý",
                    HttpStatus.BAD_REQUEST
            );
        }
        for (DoctorFacilityInput assignment : assignments) {
            addAssignment(doctor, assignment);
        }

        recordAudit(actor, "DOCTOR_CREATE", doctor, "SUCCESS");
        return toResponse(doctor);
    }

    @Transactional(readOnly = true)
    public PageResponse<DoctorResponse> list(
            UUID facilityId,
            UUID specialtyId,
            RecordStatus status,
            String keyword,
            Pageable pageable
    ) {
        authorizationService.requireAdmin();
        Account actor = authorizationService.currentAccount();
        UUID organizationScopeId = null;
        UUID facilityScopeId = null;
        if (actor.getAdminScope() == null) {
            throw forbidden();
        }

        switch (actor.getAdminScope()) {
            case SYSTEM -> {
            }
            case ORGANIZATION -> {
                if (actor.getOrganizationId() == null) {
                    throw forbidden();
                }
                organizationScopeId = actor.getOrganizationId();
                if (facilityId != null) {
                    Facility selected = getFacility(facilityId);
                    authorizationService.ensureFacilityScope(
                            selected.getOrganization().getId(),
                            selected.getId()
                    );
                }
            }
            case FACILITY -> {
                if (actor.getFacilityId() == null) {
                    throw forbidden();
                }
                facilityScopeId = actor.getFacilityId();
                if (facilityId != null && !facilityId.equals(facilityScopeId)) {
                    throw forbidden();
                }
            }
        }

        Page<Doctor> page = doctorRepository.findForAdministration(
                organizationScopeId,
                facilityScopeId,
                facilityId,
                specialtyId,
                status,
                keyword,
                pageable
        );
        List<UUID> doctorIds = page.getContent().stream().map(Doctor::getId).toList();
        Map<UUID, List<DoctorSpecialtyResponse>> specialtiesByDoctor = specialtiesByDoctor(doctorIds);
        return PageResponse.from(page, doctor -> toResponse(doctor, specialtiesByDoctor));
    }

    @Transactional(readOnly = true)
    public DoctorResponse get(UUID id) {
        authorizationService.requireAdmin();
        Doctor doctor = getDoctor(id);
        ensureDoctorScope(doctor);
        return toResponse(doctor);
    }

    @Transactional
    public DoctorResponse update(UUID id, DoctorUpdateRequest request) {
        Account actor = requireScopedDoctor(id);
        Doctor doctor = getDoctor(id);
        doctor.update(
                request.fullName().trim(),
                request.dateOfBirth(),
                request.gender(),
                request.email(),
                request.phone(),
                request.avatarUrl(),
                request.licenseNumber(),
                request.qualification(),
                request.experienceYears(),
                request.biography()
        );
        replaceSpecialties(doctor, request.specialtyIds(), request.primarySpecialtyId());
        recordAudit(actor, "DOCTOR_UPDATE", doctor, "SUCCESS");
        return toResponse(doctor);
    }

    @Transactional
    public DoctorResponse changeStatus(UUID id, RecordStatus status) {
        Account actor = requireScopedDoctor(id);
        Doctor doctor = getDoctor(id);
        if (doctor.getStatus() == status) {
            return toResponse(doctor);
        }
        doctor.changeStatus(status);
        recordAudit(actor, status == RecordStatus.ACTIVE ? "DOCTOR_ACTIVATE" : "DOCTOR_DEACTIVATE",
                doctor, "SUCCESS");
        return toResponse(doctor);
    }

    @Transactional
    public DoctorFacilityResponse addAssignment(UUID doctorId, DoctorFacilityInput request) {
        Account actor = requireScopedDoctor(doctorId);
        Doctor doctor = getDoctor(doctorId);
        DoctorFacility assignment = addAssignment(doctor, request);
        recordAudit(actor, "DOCTOR_FACILITY_ASSIGN", doctor, "SUCCESS");
        return toFacilityResponse(assignment);
    }

    @Transactional
    public DoctorResponse linkAccount(UUID doctorId, UUID accountId) {
        Account actor = requireScopedDoctor(doctorId);
        Doctor doctor = getDoctor(doctorId);
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản"));
        ensureAccountScope(actor, account);
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new BusinessException("Chỉ có thể liên kết tài khoản đang hoạt động", HttpStatus.CONFLICT);
        }
        if (account.getRoles().contains(AccountRole.ROLE_ADMIN)) {
            throw new BusinessException("Không thể liên kết tài khoản quản trị với hồ sơ bác sĩ",
                    HttpStatus.CONFLICT);
        }
        if (doctor.getAccount() != null && !doctor.getAccount().getId().equals(accountId)) {
            throw new BusinessException("Hồ sơ bác sĩ đã liên kết với một tài khoản khác", HttpStatus.CONFLICT);
        }
        if (doctorRepository.existsByAccountId(accountId)
                && (doctor.getAccount() == null || !doctor.getAccount().getId().equals(accountId))) {
            throw new BusinessException("Tài khoản đã được liên kết với hồ sơ bác sĩ khác", HttpStatus.CONFLICT);
        }
        if (doctor.getAccount() == null) {
            doctor.linkAccount(account);
            account.addRole(AccountRole.ROLE_DOCTOR);
            recordAudit(actor, "DOCTOR_ACCOUNT_LINK", doctor, "SUCCESS");
        }
        return toResponse(doctor);
    }

    @Transactional
    public DoctorFacilityResponse changeAssignmentStatus(UUID doctorId, UUID assignmentId, RecordStatus status) {
        Account actor = requireScopedDoctor(doctorId);
        DoctorFacility assignment = doctorFacilityRepository.findByIdAndDoctorId(assignmentId, doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phân công bác sĩ"));
        ensureFacilityScope(assignment.getFacility());
        if (status == RecordStatus.ACTIVE
                && (assignment.getDoctor().getStatus() != RecordStatus.ACTIVE
                || assignment.getFacility().getStatus() != RecordStatus.ACTIVE
                || assignment.getDepartment().getStatus() != RecordStatus.ACTIVE)) {
            throw new BusinessException("Không thể kích hoạt phân công khi bác sĩ, cơ sở hoặc khoa/phòng không hoạt động",
                    HttpStatus.CONFLICT);
        }
        if (assignment.getStatus() != status) {
            assignment.changeStatus(status);
            recordAudit(actor, status == RecordStatus.ACTIVE
                    ? "DOCTOR_FACILITY_ACTIVATE"
                    : "DOCTOR_FACILITY_DEACTIVATE", assignment.getDoctor(), "SUCCESS");
        }
        return toFacilityResponse(assignment);
    }

    @Transactional(readOnly = true)
    public List<DoctorFacilityResponse> listAssignments(UUID doctorId) {
        authorizationService.requireAdmin();
        Doctor doctor = getDoctor(doctorId);
        ensureDoctorScope(doctor);
        return doctorFacilityRepository.findAllByDoctorIdOrderByCreatedAtAsc(doctorId).stream()
                .filter(assignment -> inCurrentScope(assignment.getFacility()))
                .map(this::toFacilityResponse)
                .toList();
    }

    private DoctorFacility addAssignment(Doctor doctor, DoctorFacilityInput request) {
        if (doctor.getStatus() != RecordStatus.ACTIVE) {
            throw new BusinessException("Không thể phân công bác sĩ đã ngừng hoạt động", HttpStatus.CONFLICT);
        }
        if (request.endDate() != null && request.endDate().isBefore(request.startDate())) {
            throw new BusinessException("Ngày kết thúc không thể trước ngày bắt đầu", HttpStatus.BAD_REQUEST);
        }
        Facility facility = getFacility(request.facilityId());
        Department department = departmentRepository.findById(request.departmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khoa/phòng"));
        ensureFacilityScope(facility);
        if (facility.getStatus() != RecordStatus.ACTIVE
                || department.getStatus() != RecordStatus.ACTIVE
                || !department.getFacility().getId().equals(facility.getId())) {
            throw new BusinessException(
                    "Cơ sở và khoa/phòng phải đang hoạt động và thuộc cùng một cơ sở",
                    HttpStatus.BAD_REQUEST
            );
        }
        if (doctorFacilityRepository.existsByDoctorIdAndFacilityIdAndDepartmentIdAndStatus(
                doctor.getId(), facility.getId(), department.getId(), RecordStatus.ACTIVE)) {
            throw new BusinessException("Phân công đang hoạt động đã tồn tại", HttpStatus.CONFLICT);
        }
        return doctorFacilityRepository.save(new DoctorFacility(
                doctor, facility, department, request.startDate(), request.endDate()
        ));
    }

    private void replaceSpecialties(Doctor doctor, List<UUID> specialtyIds, UUID primarySpecialtyId) {
        List<UUID> requestedIds = specialtyIds == null ? List.of() : specialtyIds;
        Set<UUID> uniqueIds = new HashSet<>(requestedIds);
        if (uniqueIds.size() != requestedIds.size()) {
            throw new BusinessException("Không được lặp lại chuyên khoa", HttpStatus.BAD_REQUEST);
        }
        if (primarySpecialtyId != null && !uniqueIds.contains(primarySpecialtyId)) {
            throw new BusinessException(
                    "Chuyên khoa chính phải nằm trong danh sách chuyên khoa",
                    HttpStatus.BAD_REQUEST
            );
        }
        List<Specialty> specialties = specialtyRepository.findAllById(uniqueIds);
        if (specialties.size() != uniqueIds.size()
                || specialties.stream().anyMatch(specialty -> specialty.getStatus() != RecordStatus.ACTIVE)) {
            throw new BusinessException("Một hoặc nhiều chuyên khoa không tồn tại hoặc đã ngừng hoạt động",
                    HttpStatus.BAD_REQUEST);
        }

        doctorSpecialtyRepository.deleteAllByDoctorId(doctor.getId());
        doctorSpecialtyRepository.flush();
        for (Specialty specialty : specialties) {
            doctorSpecialtyRepository.save(new DoctorSpecialty(
                    doctor,
                    specialty,
                    specialty.getId().equals(primarySpecialtyId)
            ));
        }
    }

    private Account requireScopedDoctor(UUID doctorId) {
        authorizationService.requireAdmin();
        Account actor = authorizationService.currentAccount();
        ensureDoctorScope(getDoctor(doctorId));
        return actor;
    }

    private void ensureDoctorScope(Doctor doctor) {
        Account actor = authorizationService.currentAccount();
        if (actor.getAdminScope() == null) {
            throw forbidden();
        }
        if (actor.getAdminScope() == AdminScope.SYSTEM) {
            return;
        }
        boolean inScope = switch (actor.getAdminScope()) {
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
        if (!inScope) {
            throw forbidden();
        }
    }

    private void ensureFacilityScope(Facility facility) {
        authorizationService.ensureFacilityScope(
                facility.getOrganization().getId(),
                facility.getId()
        );
    }

    private void ensureAccountScope(Account actor, Account target) {
        boolean allowed = switch (actor.getAdminScope()) {
            case SYSTEM -> true;
            case ORGANIZATION -> actor.getOrganizationId() != null
                    && actor.getOrganizationId().equals(target.getOrganizationId());
            case FACILITY -> actor.getOrganizationId() != null
                    && actor.getFacilityId() != null
                    && actor.getOrganizationId().equals(target.getOrganizationId())
                    && actor.getFacilityId().equals(target.getFacilityId());
        };
        if (!allowed) {
            throw new BusinessException("Tài khoản nằm ngoài phạm vi quản lý", HttpStatus.FORBIDDEN);
        }
    }

    private boolean inCurrentScope(Facility facility) {
        Account actor = authorizationService.currentAccount();
        if (actor.getAdminScope() == null) {
            throw forbidden();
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

    private Facility getFacility(UUID id) {
        return facilityRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cơ sở y tế"));
    }

    private DoctorResponse toResponse(Doctor doctor) {
        return toResponse(doctor, specialtiesByDoctor(List.of(doctor.getId())));
    }

    private DoctorResponse toResponse(
            Doctor doctor,
            Map<UUID, List<DoctorSpecialtyResponse>> specialtiesByDoctor
    ) {
        return new DoctorResponse(
                doctor.getId(),
                doctor.getAccount() == null ? null : doctor.getAccount().getId(),
                doctor.getDoctorCode(),
                doctor.getFullName(),
                doctor.getDateOfBirth(),
                doctor.getGender(),
                doctor.getEmail(),
                doctor.getPhone(),
                doctor.getAvatarUrl(),
                doctor.getLicenseNumber(),
                doctor.getQualification(),
                doctor.getExperienceYears(),
                doctor.getBiography(),
                doctor.getStatus(),
                specialtiesByDoctor.getOrDefault(doctor.getId(), List.of()),
                doctor.getCreatedAt(),
                doctor.getUpdatedAt()
        );
    }

    private Map<UUID, List<DoctorSpecialtyResponse>> specialtiesByDoctor(List<UUID> doctorIds) {
        if (doctorIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, List<DoctorSpecialtyResponse>> result = new HashMap<>();
        for (DoctorSpecialty relation : doctorSpecialtyRepository.findAllByDoctorIdIn(doctorIds)) {
            result.computeIfAbsent(relation.getDoctor().getId(), ignored -> new ArrayList<>())
                    .add(new DoctorSpecialtyResponse(
                            relation.getSpecialty().getId(),
                            relation.getSpecialty().getCode(),
                            relation.getSpecialty().getName(),
                            relation.getSpecialty().getStatus(),
                            relation.isPrimary()
                    ));
        }
        return result;
    }

    private DoctorFacilityResponse toFacilityResponse(DoctorFacility assignment) {
        return new DoctorFacilityResponse(
                assignment.getId(),
                assignment.getDoctor().getId(),
                assignment.getFacility().getId(),
                assignment.getFacility().getName(),
                assignment.getDepartment().getId(),
                assignment.getDepartment().getName(),
                assignment.getStatus(),
                assignment.getStartDate(),
                assignment.getEndDate(),
                assignment.getCreatedAt(),
                assignment.getUpdatedAt()
        );
    }

    private void recordAudit(Account actor, String action, Doctor doctor, String result) {
        UUID organizationId = actor.getOrganizationId();
        UUID facilityId = actor.getFacilityId();
        auditService.record(actor.getId(), action, "DOCTOR", doctor.getId().toString(),
                result, organizationId, facilityId);
    }

    private BusinessException forbidden() {
        return new BusinessException("Không có quyền truy cập hồ sơ bác sĩ", HttpStatus.FORBIDDEN);
    }
}

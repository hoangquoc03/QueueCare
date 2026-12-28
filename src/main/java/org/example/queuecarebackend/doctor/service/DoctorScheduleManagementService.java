package org.example.queuecarebackend.doctor.service;

import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.common.exception.ResourceNotFoundException;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.doctor.dto.DoctorScheduleRequest;
import org.example.queuecarebackend.doctor.dto.DoctorScheduleResponse;
import org.example.queuecarebackend.doctor.dto.ScheduleExceptionRequest;
import org.example.queuecarebackend.doctor.dto.ScheduleExceptionResponse;
import org.example.queuecarebackend.doctor.entity.Doctor;
import org.example.queuecarebackend.doctor.entity.DoctorFacility;
import org.example.queuecarebackend.doctor.entity.DoctorSchedule;
import org.example.queuecarebackend.doctor.entity.ScheduleException;
import org.example.queuecarebackend.doctor.entity.ScheduleExceptionType;
import org.example.queuecarebackend.doctor.repository.DoctorFacilityRepository;
import org.example.queuecarebackend.doctor.repository.DoctorRepository;
import org.example.queuecarebackend.doctor.repository.DoctorScheduleRepository;
import org.example.queuecarebackend.doctor.repository.ScheduleExceptionRepository;
import org.example.queuecarebackend.department.entity.Department;
import org.example.queuecarebackend.department.repository.DepartmentRepository;
import org.example.queuecarebackend.facility.entity.Facility;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.entity.AdminScope;
import org.example.queuecarebackend.identity.service.AuditService;
import org.example.queuecarebackend.identity.service.AuthorizationService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class DoctorScheduleManagementService {
    private final DoctorRepository doctorRepository;
    private final DoctorFacilityRepository doctorFacilityRepository;
    private final DoctorScheduleRepository scheduleRepository;
    private final ScheduleExceptionRepository exceptionRepository;
    private final DepartmentRepository departmentRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public DoctorScheduleManagementService(
            DoctorRepository doctorRepository,
            DoctorFacilityRepository doctorFacilityRepository,
            DoctorScheduleRepository scheduleRepository,
            ScheduleExceptionRepository exceptionRepository,
            DepartmentRepository departmentRepository,
            AuthorizationService authorizationService,
            AuditService auditService
    ) {
        this.doctorRepository = doctorRepository;
        this.doctorFacilityRepository = doctorFacilityRepository;
        this.scheduleRepository = scheduleRepository;
        this.exceptionRepository = exceptionRepository;
        this.departmentRepository = departmentRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<DoctorScheduleResponse> list(UUID doctorId) {
        authorizationService.requireAdmin();
        Doctor doctor = getDoctor(doctorId);
        ensureDoctorScope(doctor);
        return scheduleRepository.findAllByDoctorFacilityDoctorIdAndStatus(doctorId, RecordStatus.ACTIVE)
                .stream()
                .filter(schedule -> inCurrentScope(schedule.getDoctorFacility().getFacility()))
                .map(this::toScheduleResponse)
                .toList();
    }

    @Transactional
    public DoctorScheduleResponse create(UUID doctorId, DoctorScheduleRequest request) {
        Account actor = authorizationService.currentAccount();
        authorizationService.requireAdmin();
        Doctor doctor = lockDoctor(doctorId);
        ensureDoctorScope(doctor);
        DoctorFacility assignment = getAssignment(doctorId, request.doctorFacilityId());
        ensureFacilityScope(assignment.getFacility());
        validateSchedule(assignment, request, null);
        DoctorSchedule schedule = scheduleRepository.save(new DoctorSchedule(
                assignment,
                getDepartmentForAssignment(assignment, request.departmentId()),
                request.dayOfWeek(),
                request.startTime(),
                request.endTime(),
                request.effectiveFrom(),
                request.effectiveTo(),
                request.maxPatients()
        ));
        recordAudit(actor, "DOCTOR_SCHEDULE_CREATE", schedule);
        return toScheduleResponse(schedule);
    }

    @Transactional
    public DoctorScheduleResponse update(UUID doctorId, UUID scheduleId, DoctorScheduleRequest request) {
        Account actor = authorizationService.currentAccount();
        authorizationService.requireAdmin();
        Doctor doctor = lockDoctor(doctorId);
        ensureDoctorScope(doctor);
        DoctorSchedule schedule = scheduleRepository.findByIdAndDoctorFacilityDoctorId(scheduleId, doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch khám"));
        DoctorFacility assignment = getAssignment(doctorId, request.doctorFacilityId());
        ensureFacilityScope(assignment.getFacility());
        validateSchedule(assignment, request, scheduleId);
        schedule.update(
                assignment,
                getDepartmentForAssignment(assignment, request.departmentId()),
                request.dayOfWeek(),
                request.startTime(),
                request.endTime(),
                request.effectiveFrom(),
                request.effectiveTo(),
                request.maxPatients()
        );
        recordAudit(actor, "DOCTOR_SCHEDULE_UPDATE", schedule);
        return toScheduleResponse(schedule);
    }

    @Transactional
    public DoctorScheduleResponse changeScheduleStatus(UUID doctorId, UUID scheduleId, RecordStatus status) {
        Account actor = authorizationService.currentAccount();
        authorizationService.requireAdmin();
        Doctor doctor = lockDoctor(doctorId);
        ensureDoctorScope(doctor);
        DoctorSchedule schedule = scheduleRepository.findByIdAndDoctorFacilityDoctorId(scheduleId, doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch khám"));
        ensureFacilityScope(schedule.getDoctorFacility().getFacility());
        if (status == RecordStatus.ACTIVE
                && (doctor.getStatus() != RecordStatus.ACTIVE
                || schedule.getDoctorFacility().getStatus() != RecordStatus.ACTIVE)) {
            throw new BusinessException("Không thể kích hoạt lịch khi bác sĩ hoặc phân công không hoạt động",
                    HttpStatus.CONFLICT);
        }
        if (status == RecordStatus.ACTIVE) {
            validateSchedule(
                    schedule.getDoctorFacility(),
                    new DoctorScheduleRequest(
                            schedule.getDoctorFacility().getId(),
                            schedule.getDepartment().getId(),
                            schedule.getDayOfWeek(),
                            schedule.getStartTime(),
                            schedule.getEndTime(),
                            schedule.getEffectiveFrom(),
                            schedule.getEffectiveTo(),
                            schedule.getMaxPatients()
                    ),
                    scheduleId
            );
        }
        if (schedule.getStatus() != status) {
            schedule.changeStatus(status);
            recordAudit(actor, status == RecordStatus.ACTIVE
                    ? "DOCTOR_SCHEDULE_ACTIVATE"
                    : "DOCTOR_SCHEDULE_DEACTIVATE", schedule);
        }
        return toScheduleResponse(schedule);
    }

    @Transactional(readOnly = true)
    public List<DoctorScheduleResponse> listCurrentDoctorSchedules() {
        Doctor doctor = currentDoctor();
        return scheduleRepository.findAllByDoctorFacilityDoctorIdAndStatus(doctor.getId(), RecordStatus.ACTIVE)
                .stream()
                .filter(schedule -> schedule.getDoctorFacility().getStatus() == RecordStatus.ACTIVE)
                .map(this::toScheduleResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<ScheduleExceptionResponse> listCurrentDoctorExceptions() {
        Doctor doctor = currentDoctor();
        return exceptionRepository.findAllByDoctorFacilityIdIn(
                        doctorFacilityRepository.findAllByDoctorIdOrderByCreatedAtAsc(doctor.getId()).stream()
                                .filter(assignment -> assignment.getStatus() == RecordStatus.ACTIVE)
                                .map(DoctorFacility::getId).toList()
                ).stream()
                .map(this::toExceptionResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ScheduleExceptionResponse> listExceptions(UUID doctorId) {
        authorizationService.requireAdmin();
        Doctor doctor = getDoctor(doctorId);
        ensureDoctorScope(doctor);
        return exceptionRepository.findAllByDoctorFacilityIdIn(
                        doctorFacilityRepository.findAllByDoctorIdOrderByCreatedAtAsc(doctorId).stream()
                                .filter(assignment -> inCurrentScope(assignment.getFacility()))
                                .map(DoctorFacility::getId).toList()
                ).stream()
                .map(this::toExceptionResponse)
                .toList();
    }

    @Transactional
    public ScheduleExceptionResponse createException(UUID doctorId, ScheduleExceptionRequest request) {
        Account actor = authorizationService.currentAccount();
        authorizationService.requireAdmin();
        Doctor doctor = lockDoctor(doctorId);
        ensureDoctorScope(doctor);
        DoctorFacility assignment = getAssignment(doctorId, request.doctorFacilityId());
        ensureFacilityScope(assignment.getFacility());
        validateException(assignment, request, null);
        DoctorSchedule schedule = request.doctorScheduleId() == null
                ? null
                : scheduleRepository.findByIdAndDoctorFacilityDoctorId(request.doctorScheduleId(), doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch khám"));
        ScheduleException exception = exceptionRepository.save(new ScheduleException(
                schedule,
                assignment,
                request.exceptionDate(),
                request.startTime(),
                request.endTime(),
                request.exceptionType(),
                request.reason()
        ));
        recordAudit(actor, "DOCTOR_SCHEDULE_EXCEPTION_CREATE", exception);
        return toExceptionResponse(exception);
    }

    @Transactional
    public ScheduleExceptionResponse updateException(
            UUID doctorId,
            UUID exceptionId,
            ScheduleExceptionRequest request
    ) {
        Account actor = authorizationService.currentAccount();
        authorizationService.requireAdmin();
        Doctor doctor = lockDoctor(doctorId);
        ensureDoctorScope(doctor);
        ScheduleException exception = exceptionRepository.findByIdAndDoctorFacilityDoctorId(exceptionId, doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ngoại lệ lịch khám"));
        DoctorFacility assignment = getAssignment(doctorId, request.doctorFacilityId());
        ensureFacilityScope(assignment.getFacility());
        validateException(assignment, request, exceptionId);
        DoctorSchedule schedule = request.doctorScheduleId() == null
                ? null
                : scheduleRepository.findByIdAndDoctorFacilityDoctorId(request.doctorScheduleId(), doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch khám"));
        exception.update(
                schedule,
                assignment,
                request.exceptionDate(),
                request.startTime(),
                request.endTime(),
                request.exceptionType(),
                request.reason()
        );
        recordAudit(actor, "DOCTOR_SCHEDULE_EXCEPTION_UPDATE", exception);
        return toExceptionResponse(exception);
    }

    @Transactional
    public void deleteException(UUID doctorId, UUID exceptionId) {
        Account actor = authorizationService.currentAccount();
        authorizationService.requireAdmin();
        Doctor doctor = getDoctor(doctorId);
        ensureDoctorScope(doctor);
        ScheduleException exception = exceptionRepository.findByIdAndDoctorFacilityDoctorId(exceptionId, doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ngoại lệ lịch khám"));
        ensureFacilityScope(exception.getDoctorFacility().getFacility());
        exceptionRepository.delete(exception);
        auditService.record(actor.getId(), "DOCTOR_SCHEDULE_EXCEPTION_DELETE", "SCHEDULE_EXCEPTION",
                exceptionId.toString(), "SUCCESS", exception.getDoctorFacility().getFacility()
                        .getOrganization().getId(), exception.getDoctorFacility().getFacility().getId());
    }

    private void validateSchedule(DoctorFacility assignment, DoctorScheduleRequest request, UUID exceptId) {
        if (assignment.getStatus() != RecordStatus.ACTIVE
                || assignment.getDoctor().getStatus() != RecordStatus.ACTIVE) {
            throw new BusinessException("Bác sĩ và phân công phải đang hoạt động", HttpStatus.CONFLICT);
        }
        if (!request.endTime().isAfter(request.startTime())
                || (request.effectiveTo() != null && request.effectiveTo().isBefore(request.effectiveFrom()))) {
            throw new BusinessException("Khung giờ hoặc khoảng ngày không hợp lệ", HttpStatus.BAD_REQUEST);
        }
        getDepartmentForAssignment(assignment, request.departmentId());
        for (DoctorSchedule existing : scheduleRepository.findAllByDoctorFacilityId(assignment.getId())) {
            if (existing.getStatus() != RecordStatus.ACTIVE
                    || existing.getId().equals(exceptId)
                    || existing.getDayOfWeek() != request.dayOfWeek()) {
                continue;
            }
            if (datesOverlap(request.effectiveFrom(), request.effectiveTo(),
                    existing.getEffectiveFrom(), existing.getEffectiveTo())
                    && request.startTime().isBefore(existing.getEndTime())
                    && request.endTime().isAfter(existing.getStartTime())) {
                throw new BusinessException("Lịch khám bị trùng khung giờ", HttpStatus.CONFLICT);
            }
        }
    }

    private void validateException(DoctorFacility assignment, ScheduleExceptionRequest request, UUID exceptId) {
        if (assignment.getStatus() != RecordStatus.ACTIVE
                || assignment.getDoctor().getStatus() != RecordStatus.ACTIVE) {
            throw new BusinessException("Bác sĩ và phân công phải đang hoạt động", HttpStatus.CONFLICT);
        }
        boolean exceptionAlreadyExists = exceptId == null
                ? exceptionRepository.existsByDoctorFacilityIdAndExceptionDateAndExceptionType(
                assignment.getId(), request.exceptionDate(), request.exceptionType())
                : exceptionRepository.existsByDoctorFacilityIdAndExceptionDateAndExceptionTypeAndIdNot(
                assignment.getId(), request.exceptionDate(), request.exceptionType(), exceptId);
        if (exceptionAlreadyExists) {
            throw new BusinessException("Ngoại lệ cùng loại cho ngày này đã tồn tại", HttpStatus.CONFLICT);
        }
        switch (request.exceptionType()) {
            case DAY_OFF -> {
                if (request.startTime() != null || request.endTime() != null || request.doctorScheduleId() != null) {
                    throw new BusinessException("Ngày nghỉ không nhận lịch hoặc khung giờ", HttpStatus.BAD_REQUEST);
                }
            }
            case TIME_CHANGE -> {
                if (request.doctorScheduleId() == null || request.startTime() == null || request.endTime() == null
                        || !request.endTime().isAfter(request.startTime())) {
                    throw new BusinessException("Thay đổi giờ cần lịch và khung giờ hợp lệ", HttpStatus.BAD_REQUEST);
                }
                DoctorSchedule schedule = scheduleRepository.findByIdAndDoctorFacilityDoctorId(
                                request.doctorScheduleId(), assignment.getDoctor().getId())
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch khám"));
                if (!schedule.getDoctorFacility().getId().equals(assignment.getId())
                        || schedule.getStatus() != RecordStatus.ACTIVE
                        || schedule.getEffectiveFrom().isAfter(request.exceptionDate())
                        || (schedule.getEffectiveTo() != null
                        && schedule.getEffectiveTo().isBefore(request.exceptionDate()))
                        || schedule.getDayOfWeek() != request.exceptionDate().getDayOfWeek().getValue()) {
                    throw new BusinessException("Lịch khám không áp dụng cho ngày ngoại lệ", HttpStatus.BAD_REQUEST);
                }
            }
            case EXTRA_WORK -> {
                if (request.startTime() == null || request.endTime() == null
                        || !request.endTime().isAfter(request.startTime()) || request.doctorScheduleId() != null) {
                    throw new BusinessException("Lịch tăng cường cần khung giờ hợp lệ và không nhận lịch lặp",
                            HttpStatus.BAD_REQUEST);
                }
            }
        }
    }

    private Department getDepartmentForAssignment(DoctorFacility assignment, UUID departmentId) {
        Department department = departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khoa/phòng"));
        if (!department.getFacility().getId().equals(assignment.getFacility().getId())
                || department.getStatus() != RecordStatus.ACTIVE) {
            throw new BusinessException("Khoa/phòng phải đang hoạt động và thuộc cơ sở được phân công",
                    HttpStatus.BAD_REQUEST);
        }
        return department;
    }

    private boolean datesOverlap(LocalDate firstStart, LocalDate firstEnd, LocalDate secondStart, LocalDate secondEnd) {
        return (firstEnd == null || !firstEnd.isBefore(secondStart))
                && (secondEnd == null || !secondEnd.isBefore(firstStart));
    }

    private DoctorFacility getAssignment(UUID doctorId, UUID assignmentId) {
        return doctorFacilityRepository.findByIdAndDoctorId(assignmentId, doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phân công bác sĩ"));
    }

    private Doctor lockDoctor(UUID id) {
        return doctorRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ bác sĩ"));
    }

    private Doctor getDoctor(UUID id) {
        return doctorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ bác sĩ"));
    }

    private Doctor currentDoctor() {
        Account account = authorizationService.currentAccount();
        if (!account.getRoles().contains(AccountRole.ROLE_DOCTOR)) {
            throw new BusinessException("Tài khoản không có vai trò bác sĩ", HttpStatus.FORBIDDEN);
        }
        return doctorRepository.findByAccountId(account.getId())
                .filter(doctor -> doctor.getStatus() == RecordStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ bác sĩ hoạt động"));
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
        authorizationService.ensureFacilityScope(facility.getOrganization().getId(), facility.getId());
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
            case FACILITY -> actor.getFacilityId() != null && actor.getFacilityId().equals(facility.getId());
        };
    }

    private DoctorScheduleResponse toScheduleResponse(DoctorSchedule schedule) {
        return new DoctorScheduleResponse(
                schedule.getId(),
                schedule.getDoctorFacility().getId(),
                schedule.getDoctorFacility().getFacility().getId(),
                schedule.getDepartment().getId(),
                schedule.getDepartment().getName(),
                schedule.getDayOfWeek(),
                schedule.getStartTime(),
                schedule.getEndTime(),
                schedule.getEffectiveFrom(),
                schedule.getEffectiveTo(),
                schedule.getMaxPatients(),
                schedule.getStatus(),
                schedule.getCreatedAt(),
                schedule.getUpdatedAt()
        );
    }

    private ScheduleExceptionResponse toExceptionResponse(ScheduleException exception) {
        return new ScheduleExceptionResponse(
                exception.getId(),
                exception.getDoctorSchedule() == null ? null : exception.getDoctorSchedule().getId(),
                exception.getDoctorFacility().getId(),
                exception.getExceptionDate(),
                exception.getStartTime(),
                exception.getEndTime(),
                exception.getExceptionType(),
                exception.getReason(),
                exception.getCreatedAt(),
                exception.getUpdatedAt()
        );
    }

    private void recordAudit(Account actor, String action, DoctorSchedule schedule) {
        Facility facility = schedule.getDoctorFacility().getFacility();
        auditService.record(actor.getId(), action, "DOCTOR_SCHEDULE", schedule.getId().toString(),
                "SUCCESS", facility.getOrganization().getId(), facility.getId());
    }

    private void recordAudit(Account actor, String action, ScheduleException exception) {
        Facility facility = exception.getDoctorFacility().getFacility();
        auditService.record(actor.getId(), action, "SCHEDULE_EXCEPTION", exception.getId().toString(),
                "SUCCESS", facility.getOrganization().getId(), facility.getId());
    }
}

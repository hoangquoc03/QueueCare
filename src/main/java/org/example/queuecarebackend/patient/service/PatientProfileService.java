package org.example.queuecarebackend.patient.service;

import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.common.exception.ResourceNotFoundException;
import org.example.queuecarebackend.common.response.PageResponse;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.entity.AccountStatus;
import org.example.queuecarebackend.identity.repository.AccountRepository;
import org.example.queuecarebackend.identity.service.AuthorizationService;
import org.example.queuecarebackend.patient.dto.AdminPatientProfileCreateRequest;
import org.example.queuecarebackend.patient.dto.PatientProfileCreateRequest;
import org.example.queuecarebackend.patient.dto.PatientProfileResponse;
import org.example.queuecarebackend.patient.dto.PatientProfileStatusRequest;
import org.example.queuecarebackend.patient.dto.PatientProfileUpdateRequest;
import org.example.queuecarebackend.patient.entity.PatientGender;
import org.example.queuecarebackend.patient.entity.PatientProfile;
import org.example.queuecarebackend.patient.entity.PatientProfileStatus;
import org.example.queuecarebackend.patient.repository.PatientProfileRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

@Service
public class PatientProfileService {
    private final PatientProfileRepository patientProfileRepository;
    private final AccountRepository accountRepository;
    private final AuthorizationService authorizationService;

    public PatientProfileService(
            PatientProfileRepository patientProfileRepository,
            AccountRepository accountRepository,
            AuthorizationService authorizationService
    ) {
        this.patientProfileRepository = patientProfileRepository;
        this.accountRepository = accountRepository;
        this.authorizationService = authorizationService;
    }

    @Transactional
    public PatientProfileResponse createForCurrentUser(PatientProfileCreateRequest request) {
        Account account = currentUserAccount();
        PatientProfile profile = new PatientProfile(
                account,
                nextPatientCode(),
                request.fullName().trim(),
                request.dateOfBirth(),
                request.gender(),
                normalizeOptional(request.phone()),
                normalizeOptional(request.email()),
                normalizeOptional(request.address())
        );
        return toResponse(patientProfileRepository.save(profile));
    }

    @Transactional(readOnly = true)
    public PageResponse<PatientProfileResponse> findAllForCurrentUser(Pageable pageable) {
        Account account = currentUserAccount();
        return PageResponse.from(
                patientProfileRepository.findAllByAccount_IdOrderByCreatedAtDesc(account.getId(), pageable),
                this::toResponse
        );
    }

    @Transactional(readOnly = true)
    public PatientProfileResponse findForCurrentUser(UUID id) {
        Account account = currentUserAccount();
        return toResponse(patientProfileRepository.findByIdAndAccount_Id(id, account.getId())
                .orElseThrow(this::profileNotFound));
    }

    @Transactional
    public PatientProfileResponse updateForCurrentUser(UUID id, PatientProfileUpdateRequest request) {
        Account account = currentUserAccount();
        PatientProfile profile = patientProfileRepository.findByIdAndAccount_Id(id, account.getId())
                .orElseThrow(this::profileNotFound);
        updateProfile(profile, request);
        patientProfileRepository.flush();
        return toResponse(profile);
    }

    @Transactional(readOnly = true)
    public PageResponse<PatientProfileResponse> findAllForSystemAdmin(Pageable pageable) {
        authorizationService.requireSystemAdmin();
        return PageResponse.from(patientProfileRepository.findAll(pageable), this::toResponse);
    }

    @Transactional(readOnly = true)
    public PatientProfileResponse findForSystemAdmin(UUID id) {
        authorizationService.requireSystemAdmin();
        return toResponse(patientProfileRepository.findById(id).orElseThrow(this::profileNotFound));
    }

    @Transactional
    public PatientProfileResponse createForSystemAdmin(AdminPatientProfileCreateRequest request) {
        authorizationService.requireSystemAdmin();
        Account account = accountRepository.findById(request.accountId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản"));
        PatientProfile profile = new PatientProfile(
                account,
                nextPatientCode(),
                request.fullName().trim(),
                request.dateOfBirth(),
                request.gender(),
                normalizeOptional(request.phone()),
                normalizeOptional(request.email()),
                normalizeOptional(request.address())
        );
        return toResponse(patientProfileRepository.save(profile));
    }

    @Transactional
    public PatientProfileResponse updateForSystemAdmin(UUID id, PatientProfileUpdateRequest request) {
        authorizationService.requireSystemAdmin();
        PatientProfile profile = patientProfileRepository.findById(id).orElseThrow(this::profileNotFound);
        updateProfile(profile, request);
        patientProfileRepository.flush();
        return toResponse(profile);
    }

    @Transactional
    public PatientProfileResponse changeStatusForSystemAdmin(
            UUID id,
            PatientProfileStatusRequest request
    ) {
        authorizationService.requireSystemAdmin();
        PatientProfile profile = patientProfileRepository.findById(id).orElseThrow(this::profileNotFound);
        profile.changeStatus(request.status());
        patientProfileRepository.flush();
        return toResponse(profile);
    }

    private Account currentUserAccount() {
        Account principalAccount = authorizationService.currentAccount();
        if (principalAccount.getStatus() != AccountStatus.ACTIVE
                || !principalAccount.getRoles().contains(AccountRole.ROLE_USER)) {
            throw new BusinessException("Không có quyền truy cập", HttpStatus.FORBIDDEN);
        }
        return accountRepository.findById(principalAccount.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản"));
    }

    private void updateProfile(PatientProfile profile, PatientProfileUpdateRequest request) {
        String fullName = request.fullName() == null
                ? profile.getFullName()
                : request.fullName().trim();
        if (fullName.isBlank()) {
            throw new BusinessException("Họ tên không được để trống", HttpStatus.BAD_REQUEST);
        }
        LocalDate dateOfBirth = request.dateOfBirth() == null
                ? profile.getDateOfBirth()
                : request.dateOfBirth();
        PatientGender gender = request.gender() == null ? profile.getGender() : request.gender();
        profile.update(
                fullName,
                dateOfBirth,
                gender,
                request.phone() == null ? profile.getPhone() : normalizeOptional(request.phone()),
                request.email() == null ? profile.getEmail() : normalizeOptional(request.email()),
                request.address() == null ? profile.getAddress() : normalizeOptional(request.address())
        );
    }

    private String nextPatientCode() {
        String code;
        do {
            code = "PT-" + UUID.randomUUID().toString().replace("-", "").toUpperCase(Locale.ROOT);
        } while (patientProfileRepository.existsByPatientCode(code));
        return code;
    }

    private ResourceNotFoundException profileNotFound() {
        return new ResourceNotFoundException("Không tìm thấy hồ sơ bệnh nhân");
    }

    private PatientProfileResponse toResponse(PatientProfile profile) {
        return new PatientProfileResponse(
                profile.getId(),
                profile.getPatientCode(),
                profile.getAccountId(),
                profile.getFullName(),
                profile.getDateOfBirth(),
                profile.getGender(),
                profile.getPhone(),
                profile.getEmail(),
                profile.getAddress(),
                profile.getStatus(),
                profile.getCreatedAt(),
                profile.getUpdatedAt()
        );
    }

    private String normalizeOptional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}

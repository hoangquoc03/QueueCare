package org.example.queuecarebackend.doctor.service;

import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.common.exception.ResourceNotFoundException;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.doctor.dto.DoctorFacilityResponse;
import org.example.queuecarebackend.doctor.dto.DoctorResponse;
import org.example.queuecarebackend.doctor.dto.DoctorSelfUpdateRequest;
import org.example.queuecarebackend.doctor.dto.DoctorSpecialtyResponse;
import org.example.queuecarebackend.doctor.entity.Doctor;
import org.example.queuecarebackend.doctor.entity.DoctorFacility;
import org.example.queuecarebackend.doctor.entity.DoctorSpecialty;
import org.example.queuecarebackend.doctor.repository.DoctorFacilityRepository;
import org.example.queuecarebackend.doctor.repository.DoctorRepository;
import org.example.queuecarebackend.doctor.repository.DoctorSpecialtyRepository;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.service.AuditService;
import org.example.queuecarebackend.identity.service.AuthorizationService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class DoctorSelfService {
    private final DoctorRepository doctorRepository;
    private final DoctorSpecialtyRepository doctorSpecialtyRepository;
    private final DoctorFacilityRepository doctorFacilityRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public DoctorSelfService(
            DoctorRepository doctorRepository,
            DoctorSpecialtyRepository doctorSpecialtyRepository,
            DoctorFacilityRepository doctorFacilityRepository,
            AuthorizationService authorizationService,
            AuditService auditService
    ) {
        this.doctorRepository = doctorRepository;
        this.doctorSpecialtyRepository = doctorSpecialtyRepository;
        this.doctorFacilityRepository = doctorFacilityRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public DoctorResponse getProfile() {
        return toResponse(currentDoctor());
    }

    @Transactional
    public DoctorResponse updateProfile(DoctorSelfUpdateRequest request) {
        Account account = authorizationService.currentAccount();
        Doctor doctor = currentDoctor();
        doctor.update(
                request.fullName() == null ? doctor.getFullName() : request.fullName().trim(),
                request.dateOfBirth() == null ? doctor.getDateOfBirth() : request.dateOfBirth(),
                request.gender() == null ? doctor.getGender() : request.gender(),
                request.email() == null ? doctor.getEmail() : request.email(),
                request.phone() == null ? doctor.getPhone() : request.phone(),
                request.avatarUrl() == null ? doctor.getAvatarUrl() : request.avatarUrl(),
                doctor.getLicenseNumber(),
                doctor.getQualification(),
                doctor.getExperienceYears(),
                request.biography() == null ? doctor.getBiography() : request.biography()
        );
        auditService.record(account.getId(), "DOCTOR_SELF_PROFILE_UPDATE", "DOCTOR",
                doctor.getId().toString(), "SUCCESS", account.getOrganizationId(), account.getFacilityId());
        return toResponse(doctor);
    }

    @Transactional(readOnly = true)
    public List<DoctorFacilityResponse> getFacilities() {
        Doctor doctor = currentDoctor();
        return doctorFacilityRepository.findAllByDoctorIdOrderByCreatedAtAsc(doctor.getId()).stream()
                .filter(assignment -> assignment.getStatus() == RecordStatus.ACTIVE)
                .map(this::toFacilityResponse)
                .toList();
    }

    private Doctor currentDoctor() {
        Account account = authorizationService.currentAccount();
        if (!account.getRoles().contains(AccountRole.ROLE_DOCTOR)) {
            throw new BusinessException("Tài khoản không có vai trò bác sĩ", HttpStatus.FORBIDDEN);
        }
        Doctor doctor = doctorRepository.findByAccountId(account.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ bác sĩ"));
        if (doctor.getStatus() != RecordStatus.ACTIVE) {
            throw new BusinessException("Hồ sơ bác sĩ không hoạt động", HttpStatus.FORBIDDEN);
        }
        return doctor;
    }

    private DoctorResponse toResponse(Doctor doctor) {
        List<DoctorSpecialtyResponse> specialties = doctorSpecialtyRepository
                .findAllByDoctorId(doctor.getId()).stream()
                .map(this::toSpecialtyResponse)
                .toList();
        return new DoctorResponse(
                doctor.getId(),
                doctor.getAccount().getId(),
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
                specialties,
                doctor.getCreatedAt(),
                doctor.getUpdatedAt()
        );
    }

    private DoctorSpecialtyResponse toSpecialtyResponse(DoctorSpecialty relation) {
        return new DoctorSpecialtyResponse(
                relation.getSpecialty().getId(),
                relation.getSpecialty().getCode(),
                relation.getSpecialty().getName(),
                relation.getSpecialty().getStatus(),
                relation.isPrimary()
        );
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
}

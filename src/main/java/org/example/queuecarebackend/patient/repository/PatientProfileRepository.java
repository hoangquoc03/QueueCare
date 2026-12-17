package org.example.queuecarebackend.patient.repository;

import org.example.queuecarebackend.patient.entity.PatientProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PatientProfileRepository extends JpaRepository<PatientProfile, UUID> {
    Page<PatientProfile> findAllByAccount_IdOrderByCreatedAtDesc(UUID accountId, Pageable pageable);

    Optional<PatientProfile> findByIdAndAccount_Id(UUID id, UUID accountId);

    boolean existsByPatientCode(String patientCode);
}

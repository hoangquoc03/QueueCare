package org.example.queuecarebackend.medicalservice.repository;

import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.medicalservice.entity.MedicalService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

public interface MedicalServiceRepository extends JpaRepository<MedicalService, UUID>,
        JpaSpecificationExecutor<MedicalService> {
    boolean existsByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCaseAndIdNot(String code, UUID id);
    Page<MedicalService> findAllByStatus(RecordStatus status, Pageable pageable);
}

package org.example.queuecarebackend.specialty.repository;

import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.specialty.entity.Specialty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

public interface SpecialtyRepository extends JpaRepository<Specialty, UUID>,
        JpaSpecificationExecutor<Specialty> {
    boolean existsByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCaseAndIdNot(String code, UUID id);
    boolean existsByNameIgnoreCase(String name);
    boolean existsByNameIgnoreCaseAndIdNot(String name, UUID id);
    Page<Specialty> findAllByStatus(RecordStatus status, Pageable pageable);
}

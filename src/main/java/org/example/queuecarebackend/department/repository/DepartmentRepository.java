package org.example.queuecarebackend.department.repository;

import org.example.queuecarebackend.department.entity.Department;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface DepartmentRepository extends JpaRepository<Department, UUID> {
    boolean existsByFacilityIdAndNameIgnoreCase(UUID facilityId, String name);

    boolean existsByFacilityIdAndNameIgnoreCaseAndIdNot(UUID facilityId, String name, UUID id);

    Page<Department> findAllByFacilityId(UUID facilityId, Pageable pageable);
    Page<Department> findAllByStatus(org.example.queuecarebackend.common.persistence.RecordStatus status, Pageable pageable);
    Page<Department> findAllByFacilityIdAndStatus(UUID facilityId,
                                                   org.example.queuecarebackend.common.persistence.RecordStatus status,
                                                   Pageable pageable);
}

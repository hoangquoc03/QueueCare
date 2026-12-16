package org.example.queuecarebackend.facility.repository;

import org.example.queuecarebackend.facility.entity.Facility;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface FacilityRepository extends JpaRepository<Facility, UUID> {
    boolean existsByOrganizationIdAndNameIgnoreCase(UUID organizationId, String name);

    boolean existsByOrganizationIdAndNameIgnoreCaseAndIdNot(
            UUID organizationId,
            String name,
            UUID id
    );

    Page<Facility> findAllByOrganizationId(UUID organizationId, Pageable pageable);
    Page<Facility> findAllByStatus(org.example.queuecarebackend.common.persistence.RecordStatus status, Pageable pageable);
    Page<Facility> findAllByOrganizationIdAndStatus(UUID organizationId,
                                                      org.example.queuecarebackend.common.persistence.RecordStatus status,
                                                      Pageable pageable);
}

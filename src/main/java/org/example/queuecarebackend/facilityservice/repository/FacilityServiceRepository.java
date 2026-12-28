package org.example.queuecarebackend.facilityservice.repository;

import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.facilityservice.entity.FacilityService;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FacilityServiceRepository extends JpaRepository<FacilityService, UUID> {
    List<FacilityService> findAllByFacilityId(UUID facilityId);
    List<FacilityService> findAllByFacilityIdAndStatus(UUID facilityId, RecordStatus status);
    Optional<FacilityService> findByIdAndFacilityId(UUID id, UUID facilityId);
    boolean existsByFacilityIdAndServiceId(UUID facilityId, UUID serviceId);
    boolean existsByFacilityIdAndServiceIdAndIdNot(UUID facilityId, UUID serviceId, UUID id);
}

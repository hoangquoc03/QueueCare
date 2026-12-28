package org.example.queuecarebackend.doctor.repository;

import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.doctor.entity.DoctorService;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DoctorServiceRepository extends JpaRepository<DoctorService, UUID> {
    List<DoctorService> findAllByDoctorId(UUID doctorId);
    List<DoctorService> findAllByDoctorAccountIdAndStatus(UUID accountId, RecordStatus status);
    Optional<DoctorService> findByIdAndDoctorId(UUID id, UUID doctorId);
    boolean existsByDoctorIdAndFacilityServiceId(UUID doctorId, UUID facilityServiceId);
    boolean existsByDoctorIdAndFacilityServiceIdAndIdNot(UUID doctorId, UUID facilityServiceId, UUID id);
}

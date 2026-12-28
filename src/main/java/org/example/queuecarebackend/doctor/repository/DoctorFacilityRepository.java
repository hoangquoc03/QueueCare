package org.example.queuecarebackend.doctor.repository;

import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.doctor.entity.DoctorFacility;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DoctorFacilityRepository extends JpaRepository<DoctorFacility, UUID> {
    List<DoctorFacility> findAllByDoctorIdOrderByCreatedAtAsc(UUID doctorId);
    List<DoctorFacility> findAllByDoctorIdAndFacilityOrganizationIdOrderByCreatedAtAsc(
            UUID doctorId,
            UUID organizationId
    );
    List<DoctorFacility> findAllByDoctorIdAndFacilityIdOrderByCreatedAtAsc(UUID doctorId, UUID facilityId);
    Optional<DoctorFacility> findByIdAndDoctorId(UUID id, UUID doctorId);
    boolean existsByDoctorIdAndFacilityIdAndDepartmentIdAndStatus(
            UUID doctorId,
            UUID facilityId,
            UUID departmentId,
            RecordStatus status
    );
    boolean existsByDoctorIdAndFacilityIdAndStatus(UUID doctorId, UUID facilityId, RecordStatus status);
    boolean existsByDoctorIdAndFacilityOrganizationId(UUID doctorId, UUID organizationId);
    boolean existsByDoctorIdAndFacilityId(UUID doctorId, UUID facilityId);
}

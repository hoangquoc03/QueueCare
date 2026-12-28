package org.example.queuecarebackend.doctor.repository;

import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.doctor.entity.DoctorSchedule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DoctorScheduleRepository extends JpaRepository<DoctorSchedule, UUID> {
    List<DoctorSchedule> findAllByDoctorFacilityDoctorIdAndStatus(UUID doctorId, RecordStatus status);
    List<DoctorSchedule> findAllByDoctorFacilityId(UUID doctorFacilityId);
    List<DoctorSchedule> findAllByDoctorFacilityDoctorAccountIdAndStatus(UUID accountId, RecordStatus status);
    Optional<DoctorSchedule> findByIdAndDoctorFacilityDoctorId(UUID id, UUID doctorId);
}

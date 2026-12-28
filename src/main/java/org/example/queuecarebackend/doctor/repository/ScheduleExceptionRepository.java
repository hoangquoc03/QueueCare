package org.example.queuecarebackend.doctor.repository;

import org.example.queuecarebackend.doctor.entity.ScheduleException;
import org.example.queuecarebackend.doctor.entity.ScheduleExceptionType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ScheduleExceptionRepository extends JpaRepository<ScheduleException, UUID> {
    List<ScheduleException> findAllByDoctorFacilityId(UUID doctorFacilityId);
    List<ScheduleException> findAllByDoctorFacilityIdIn(List<UUID> doctorFacilityIds);
    List<ScheduleException> findAllByDoctorFacilityDoctorAccountId(UUID accountId);
    List<ScheduleException> findAllByDoctorFacilityIdAndExceptionDate(UUID doctorFacilityId, LocalDate exceptionDate);
    Optional<ScheduleException> findByIdAndDoctorFacilityDoctorId(UUID id, UUID doctorId);
    boolean existsByDoctorFacilityIdAndExceptionDateAndExceptionType(
            UUID doctorFacilityId,
            LocalDate exceptionDate,
            ScheduleExceptionType exceptionType
    );
    boolean existsByDoctorFacilityIdAndExceptionDateAndExceptionTypeAndIdNot(
            UUID doctorFacilityId,
            LocalDate exceptionDate,
            ScheduleExceptionType exceptionType,
            UUID id
    );
}

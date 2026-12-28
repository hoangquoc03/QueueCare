package org.example.queuecarebackend.doctor.repository;

import org.example.queuecarebackend.doctor.entity.DoctorSpecialty;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DoctorSpecialtyRepository extends JpaRepository<DoctorSpecialty, UUID> {
    List<DoctorSpecialty> findAllByDoctorId(UUID doctorId);
    List<DoctorSpecialty> findAllByDoctorIdIn(List<UUID> doctorIds);
    void deleteAllByDoctorId(UUID doctorId);
    boolean existsByDoctorIdAndSpecialtyId(UUID doctorId, UUID specialtyId);
    long countByDoctorIdAndPrimaryTrue(UUID doctorId);
}

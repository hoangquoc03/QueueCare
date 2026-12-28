package org.example.queuecarebackend.medicalservice.repository;

import org.example.queuecarebackend.medicalservice.entity.ServiceSpecialty;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ServiceSpecialtyRepository extends JpaRepository<ServiceSpecialty, UUID> {
    List<ServiceSpecialty> findAllByServiceId(UUID serviceId);
}

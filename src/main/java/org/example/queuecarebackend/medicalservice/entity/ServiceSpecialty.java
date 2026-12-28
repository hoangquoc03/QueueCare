package org.example.queuecarebackend.medicalservice.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.example.queuecarebackend.common.persistence.AuditableEntity;
import org.example.queuecarebackend.specialty.entity.Specialty;

@Entity
@Table(
        name = "service_specialties",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_service_specialties_service_specialty",
                columnNames = {"service_id", "specialty_id"}
        )
)
public class ServiceSpecialty extends AuditableEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "service_id", nullable = false)
    private MedicalService service;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "specialty_id", nullable = false)
    private Specialty specialty;

    protected ServiceSpecialty() {
    }

    public ServiceSpecialty(MedicalService service, Specialty specialty) {
        this.service = service;
        this.specialty = specialty;
    }

    public MedicalService getService() { return service; }
    public Specialty getSpecialty() { return specialty; }
}

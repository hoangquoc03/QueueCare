package org.example.queuecarebackend.doctor.entity;

import jakarta.persistence.Column;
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
        name = "doctor_specialties",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_doctor_specialties_doctor_specialty",
                columnNames = {"doctor_id", "specialty_id"}
        )
)
public class DoctorSpecialty extends AuditableEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "doctor_id", nullable = false)
    private Doctor doctor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "specialty_id", nullable = false)
    private Specialty specialty;

    @Column(name = "is_primary", nullable = false)
    private boolean primary;

    protected DoctorSpecialty() {
    }

    public DoctorSpecialty(Doctor doctor, Specialty specialty, boolean primary) {
        this.doctor = doctor;
        this.specialty = specialty;
        this.primary = primary;
    }

    public Doctor getDoctor() { return doctor; }
    public Specialty getSpecialty() { return specialty; }
    public boolean isPrimary() { return primary; }
    public void setPrimary(boolean primary) { this.primary = primary; }
}

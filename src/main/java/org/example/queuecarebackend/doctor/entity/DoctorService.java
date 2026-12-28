package org.example.queuecarebackend.doctor.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.example.queuecarebackend.common.persistence.AuditableEntity;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.facilityservice.entity.FacilityService;

@Entity
@Table(
        name = "doctor_services",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_doctor_services_doctor_facility_service",
                columnNames = {"doctor_id", "facility_service_id"}
        )
)
public class DoctorService extends AuditableEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "doctor_id", nullable = false)
    private Doctor doctor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "facility_service_id", nullable = false)
    private FacilityService facilityService;

    @Enumerated(EnumType.STRING)
    @jakarta.persistence.Column(nullable = false, length = 20)
    private RecordStatus status = RecordStatus.ACTIVE;

    protected DoctorService() {
    }

    public DoctorService(Doctor doctor, FacilityService facilityService) {
        this.doctor = doctor;
        this.facilityService = facilityService;
    }

    public void changeStatus(RecordStatus status) { this.status = status; }
    public Doctor getDoctor() { return doctor; }
    public FacilityService getFacilityService() { return facilityService; }
    public RecordStatus getStatus() { return status; }
}

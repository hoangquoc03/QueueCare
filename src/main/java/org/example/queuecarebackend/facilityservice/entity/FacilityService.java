package org.example.queuecarebackend.facilityservice.entity;

import jakarta.persistence.Column;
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
import org.example.queuecarebackend.facility.entity.Facility;
import org.example.queuecarebackend.medicalservice.entity.MedicalService;

import java.math.BigDecimal;

@Entity
@Table(
        name = "facility_services",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_facility_services_facility_service",
                columnNames = {"facility_id", "service_id"}
        )
)
public class FacilityService extends AuditableEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "facility_id", nullable = false)
    private Facility facility;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "service_id", nullable = false)
    private MedicalService service;

    @Column(precision = 12, scale = 2)
    private BigDecimal price;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RecordStatus status = RecordStatus.ACTIVE;

    protected FacilityService() {
    }

    public FacilityService(Facility facility, MedicalService service, BigDecimal price) {
        this.facility = facility;
        this.service = service;
        this.price = price;
    }

    public void update(BigDecimal price) { this.price = price; }
    public void changeStatus(RecordStatus status) { this.status = status; }
    public Facility getFacility() { return facility; }
    public MedicalService getService() { return service; }
    public BigDecimal getPrice() { return price; }
    public RecordStatus getStatus() { return status; }
}

package org.example.queuecarebackend.medicalservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import org.example.queuecarebackend.common.persistence.AuditableEntity;
import org.example.queuecarebackend.common.persistence.RecordStatus;

import java.math.BigDecimal;

@Entity
@Table(name = "medical_services")
public class MedicalService extends AuditableEntity {
    @Column(nullable = false, unique = true, length = 30)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(name = "duration_minutes")
    private Integer durationMinutes;

    @Column(name = "base_price", precision = 12, scale = 2)
    private BigDecimal basePrice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RecordStatus status = RecordStatus.ACTIVE;

    protected MedicalService() {
    }

    public MedicalService(
            String code,
            String name,
            String description,
            Integer durationMinutes,
            BigDecimal basePrice
    ) {
        update(code, name, description, durationMinutes, basePrice);
    }

    public void update(
            String code,
            String name,
            String description,
            Integer durationMinutes,
            BigDecimal basePrice
    ) {
        this.code = code;
        this.name = name;
        this.description = description;
        this.durationMinutes = durationMinutes;
        this.basePrice = basePrice;
    }

    public void changeStatus(RecordStatus status) { this.status = status; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public Integer getDurationMinutes() { return durationMinutes; }
    public BigDecimal getBasePrice() { return basePrice; }
    public RecordStatus getStatus() { return status; }
}

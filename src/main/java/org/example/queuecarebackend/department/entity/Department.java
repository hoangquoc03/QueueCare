package org.example.queuecarebackend.department.entity;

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

import java.util.Locale;

@Entity
@Table(
        name = "departments",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_departments_facility_name",
        columnNames = {"facility_id", "name_normalized"}
        )
)
public class Department extends AuditableEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "facility_id", nullable = false)
    private Facility facility;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(name = "name_normalized", nullable = false, length = 150)
    private String normalizedName;

    @Column(length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private RecordStatus status = RecordStatus.ACTIVE;

    protected Department() {
    }

    public Department(Facility facility, String name, String description) {
        this.facility = facility;
        this.name = name;
        this.normalizedName = normalizeName(name);
        this.description = description;
    }

    public void update(Facility facility, String name, String description) {
        this.facility = facility;
        this.name = name;
        this.normalizedName = normalizeName(name);
        this.description = description;
    }

    public void changeStatus(RecordStatus status) {
        this.status = status;
    }

    public Facility getFacility() {
        return facility;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public RecordStatus getStatus() {
        return status;
    }

    private String normalizeName(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }
}

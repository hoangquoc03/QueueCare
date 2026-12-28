package org.example.queuecarebackend.specialty.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import org.example.queuecarebackend.common.persistence.AuditableEntity;
import org.example.queuecarebackend.common.persistence.RecordStatus;

@Entity
@Table(name = "specialties")
public class Specialty extends AuditableEntity {
    @Column(nullable = false, unique = true, length = 30)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RecordStatus status = RecordStatus.ACTIVE;

    protected Specialty() {
    }

    public Specialty(String code, String name, String description) {
        update(code, name, description);
    }

    public void update(String code, String name, String description) {
        this.code = code;
        this.name = name;
        this.description = description;
    }

    public void changeStatus(RecordStatus status) { this.status = status; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public RecordStatus getStatus() { return status; }
}

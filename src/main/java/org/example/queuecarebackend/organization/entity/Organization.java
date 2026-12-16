package org.example.queuecarebackend.organization.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.example.queuecarebackend.common.persistence.AuditableEntity;
import org.example.queuecarebackend.common.persistence.RecordStatus;

import java.util.Locale;

@Entity
@Table(
        name = "organizations",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_organizations_name_normalized", columnNames = "name_normalized"),
                @UniqueConstraint(name = "uk_organizations_email", columnNames = "email")
        }
)
public class Organization extends AuditableEntity {
    @Column(nullable = false, length = 150)
    private String name;

    @Column(name = "name_normalized", nullable = false, length = 150)
    private String normalizedName;

    @Column(length = 254)
    private String email;

    @Column(length = 30)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private RecordStatus status = RecordStatus.ACTIVE;

    protected Organization() {
    }

    public Organization(String name, String email, String phone) {
        this.name = name;
        this.normalizedName = normalizeName(name);
        this.email = email;
        this.phone = phone;
    }

    public void update(String name, String email, String phone) {
        this.name = name;
        this.normalizedName = normalizeName(name);
        this.email = email;
        this.phone = phone;
    }

    public void changeStatus(RecordStatus status) {
        this.status = status;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public RecordStatus getStatus() {
        return status;
    }

    private String normalizeName(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }
}

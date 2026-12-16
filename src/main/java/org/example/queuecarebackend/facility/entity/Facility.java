package org.example.queuecarebackend.facility.entity;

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
import org.example.queuecarebackend.organization.entity.Organization;

import java.util.Locale;

@Entity
@Table(
        name = "facilities",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_facilities_organization_name",
        columnNames = {"organization_id", "name_normalized"}
        )
)
public class Facility extends AuditableEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(name = "name_normalized", nullable = false, length = 150)
    private String normalizedName;

    @Column(nullable = false, length = 500)
    private String address;

    @Column(length = 254)
    private String email;

    @Column(length = 30)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private RecordStatus status = RecordStatus.ACTIVE;

    protected Facility() {
    }

    public Facility(Organization organization, String name, String address, String email, String phone) {
        this.organization = organization;
        this.name = name;
        this.normalizedName = normalizeName(name);
        this.address = address;
        this.email = email;
        this.phone = phone;
    }

    public void update(Organization organization, String name, String address, String email, String phone) {
        this.organization = organization;
        this.name = name;
        this.normalizedName = normalizeName(name);
        this.address = address;
        this.email = email;
        this.phone = phone;
    }

    public void changeStatus(RecordStatus status) {
        this.status = status;
    }

    public Organization getOrganization() {
        return organization;
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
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

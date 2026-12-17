package org.example.queuecarebackend.patient.entity;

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
import org.example.queuecarebackend.identity.entity.Account;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(
        name = "patient_profiles",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_patient_profiles_patient_code",
                columnNames = "patient_code"
        )
)
public class PatientProfile extends AuditableEntity {
    @Column(name = "patient_code", nullable = false, length = 35, updatable = false)
    private String patientCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false, updatable = false)
    private Account account;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private PatientGender gender;

    @Column(length = 30)
    private String phone;

    @Column(length = 254)
    private String email;

    @Column(length = 500)
    private String address;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private PatientProfileStatus status = PatientProfileStatus.ACTIVE;

    protected PatientProfile() {
    }

    public PatientProfile(
            Account account,
            String patientCode,
            String fullName,
            LocalDate dateOfBirth,
            PatientGender gender,
            String phone,
            String email,
            String address
    ) {
        this.account = account;
        this.patientCode = patientCode;
        this.fullName = fullName;
        this.dateOfBirth = dateOfBirth;
        this.gender = gender == null ? PatientGender.UNKNOWN : gender;
        this.phone = phone;
        this.email = email;
        this.address = address;
    }

    public void update(
            String fullName,
            LocalDate dateOfBirth,
            PatientGender gender,
            String phone,
            String email,
            String address
    ) {
        this.fullName = fullName;
        this.dateOfBirth = dateOfBirth;
        this.gender = gender;
        this.phone = phone;
        this.email = email;
        this.address = address;
    }

    public void changeStatus(PatientProfileStatus status) {
        this.status = status;
    }

    public UUID getAccountId() {
        return account.getId();
    }

    public String getPatientCode() {
        return patientCode;
    }

    public String getFullName() {
        return fullName;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public PatientGender getGender() {
        return gender;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    public String getAddress() {
        return address;
    }

    public PatientProfileStatus getStatus() {
        return status;
    }
}

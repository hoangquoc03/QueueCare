package org.example.queuecarebackend.doctor.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.example.queuecarebackend.common.persistence.AuditableEntity;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.identity.entity.Account;

import java.time.LocalDate;

@Entity
@Table(name = "doctors")
public class Doctor extends AuditableEntity {
    @OneToOne
    @JoinColumn(name = "account_id", unique = true)
    private Account account;

    @Column(name = "doctor_code", nullable = false, unique = true, length = 30)
    private String doctorCode;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(length = 20)
    private String gender;

    @Column(length = 254)
    private String email;

    @Column(length = 30)
    private String phone;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    @Column(name = "license_number", length = 100)
    private String licenseNumber;

    @Column(length = 150)
    private String qualification;

    @Column(name = "experience_years")
    private Integer experienceYears;

    @Column(columnDefinition = "text")
    private String biography;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RecordStatus status = RecordStatus.ACTIVE;

    protected Doctor() {
    }

    public Doctor(
            String doctorCode,
            String fullName,
            LocalDate dateOfBirth,
            String gender,
            String email,
            String phone,
            String avatarUrl,
            String licenseNumber,
            String qualification,
            Integer experienceYears,
            String biography
    ) {
        this.doctorCode = doctorCode;
        update(fullName, dateOfBirth, gender, email, phone, avatarUrl, licenseNumber,
                qualification, experienceYears, biography);
    }

    public void update(
            String fullName,
            LocalDate dateOfBirth,
            String gender,
            String email,
            String phone,
            String avatarUrl,
            String licenseNumber,
            String qualification,
            Integer experienceYears,
            String biography
    ) {
        this.fullName = fullName;
        this.dateOfBirth = dateOfBirth;
        this.gender = gender;
        this.email = email;
        this.phone = phone;
        this.avatarUrl = avatarUrl;
        this.licenseNumber = licenseNumber;
        this.qualification = qualification;
        this.experienceYears = experienceYears;
        this.biography = biography;
    }

    public void linkAccount(Account account) {
        this.account = account;
    }

    public void changeStatus(RecordStatus status) {
        this.status = status;
    }

    public Account getAccount() { return account; }
    public String getDoctorCode() { return doctorCode; }
    public String getFullName() { return fullName; }
    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public String getGender() { return gender; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getAvatarUrl() { return avatarUrl; }
    public String getLicenseNumber() { return licenseNumber; }
    public String getQualification() { return qualification; }
    public Integer getExperienceYears() { return experienceYears; }
    public String getBiography() { return biography; }
    public RecordStatus getStatus() { return status; }
}

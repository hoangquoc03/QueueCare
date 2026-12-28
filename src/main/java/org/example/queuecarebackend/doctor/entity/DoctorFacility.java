package org.example.queuecarebackend.doctor.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.example.queuecarebackend.common.persistence.AuditableEntity;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.department.entity.Department;
import org.example.queuecarebackend.facility.entity.Facility;

import java.time.LocalDate;

@Entity
@Table(name = "doctor_facilities")
public class DoctorFacility extends AuditableEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "doctor_id", nullable = false)
    private Doctor doctor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "facility_id", nullable = false)
    private Facility facility;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RecordStatus status = RecordStatus.ACTIVE;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    protected DoctorFacility() {
    }

    public DoctorFacility(
            Doctor doctor,
            Facility facility,
            Department department,
            LocalDate startDate,
            LocalDate endDate
    ) {
        this.doctor = doctor;
        this.facility = facility;
        this.department = department;
        this.startDate = startDate;
        this.endDate = endDate;
    }

    public void update(Department department, LocalDate startDate, LocalDate endDate) {
        this.department = department;
        this.startDate = startDate;
        this.endDate = endDate;
    }

    public void changeStatus(RecordStatus status) { this.status = status; }
    public Doctor getDoctor() { return doctor; }
    public Facility getFacility() { return facility; }
    public Department getDepartment() { return department; }
    public RecordStatus getStatus() { return status; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
}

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

import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "doctor_schedules")
public class DoctorSchedule extends AuditableEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "doctor_facility_id", nullable = false)
    private DoctorFacility doctorFacility;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;

    @Column(name = "day_of_week", nullable = false)
    private short dayOfWeek;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "max_patients", nullable = false)
    private int maxPatients;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RecordStatus status = RecordStatus.ACTIVE;

    protected DoctorSchedule() {
    }

    public DoctorSchedule(
            DoctorFacility doctorFacility,
            Department department,
            short dayOfWeek,
            LocalTime startTime,
            LocalTime endTime,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            int maxPatients
    ) {
        update(doctorFacility, department, dayOfWeek, startTime, endTime,
                effectiveFrom, effectiveTo, maxPatients);
    }

    public void update(
            DoctorFacility doctorFacility,
            Department department,
            short dayOfWeek,
            LocalTime startTime,
            LocalTime endTime,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            int maxPatients
    ) {
        this.doctorFacility = doctorFacility;
        this.department = department;
        this.dayOfWeek = dayOfWeek;
        this.startTime = startTime;
        this.endTime = endTime;
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
        this.maxPatients = maxPatients;
    }

    public void changeStatus(RecordStatus status) { this.status = status; }
    public DoctorFacility getDoctorFacility() { return doctorFacility; }
    public Department getDepartment() { return department; }
    public short getDayOfWeek() { return dayOfWeek; }
    public LocalTime getStartTime() { return startTime; }
    public LocalTime getEndTime() { return endTime; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public LocalDate getEffectiveTo() { return effectiveTo; }
    public int getMaxPatients() { return maxPatients; }
    public RecordStatus getStatus() { return status; }
}

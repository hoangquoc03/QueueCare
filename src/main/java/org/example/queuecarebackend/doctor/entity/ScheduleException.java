package org.example.queuecarebackend.doctor.entity;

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

import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(
        name = "schedule_exceptions",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_schedule_exceptions_assignment_date_type",
                columnNames = {"doctor_facility_id", "exception_date", "exception_type"}
        )
)
public class ScheduleException extends AuditableEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "doctor_schedule_id")
    private DoctorSchedule doctorSchedule;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "doctor_facility_id", nullable = false)
    private DoctorFacility doctorFacility;

    @Column(name = "exception_date", nullable = false)
    private LocalDate exceptionDate;

    @Column(name = "start_time")
    private LocalTime startTime;

    @Column(name = "end_time")
    private LocalTime endTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "exception_type", nullable = false, length = 30)
    private ScheduleExceptionType exceptionType;

    @Column(length = 500)
    private String reason;

    protected ScheduleException() {
    }

    public ScheduleException(
            DoctorSchedule doctorSchedule,
            DoctorFacility doctorFacility,
            LocalDate exceptionDate,
            LocalTime startTime,
            LocalTime endTime,
            ScheduleExceptionType exceptionType,
            String reason
    ) {
        update(doctorSchedule, doctorFacility, exceptionDate, startTime, endTime, exceptionType, reason);
    }

    public void update(
            DoctorSchedule doctorSchedule,
            DoctorFacility doctorFacility,
            LocalDate exceptionDate,
            LocalTime startTime,
            LocalTime endTime,
            ScheduleExceptionType exceptionType,
            String reason
    ) {
        this.doctorSchedule = doctorSchedule;
        this.doctorFacility = doctorFacility;
        this.exceptionDate = exceptionDate;
        this.startTime = startTime;
        this.endTime = endTime;
        this.exceptionType = exceptionType;
        this.reason = reason;
    }

    public DoctorSchedule getDoctorSchedule() { return doctorSchedule; }
    public DoctorFacility getDoctorFacility() { return doctorFacility; }
    public LocalDate getExceptionDate() { return exceptionDate; }
    public LocalTime getStartTime() { return startTime; }
    public LocalTime getEndTime() { return endTime; }
    public ScheduleExceptionType getExceptionType() { return exceptionType; }
    public String getReason() { return reason; }
}

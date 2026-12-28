package org.example.queuecarebackend.doctor.controller;

import jakarta.validation.Valid;
import org.example.queuecarebackend.common.dto.StatusUpdateRequest;
import org.example.queuecarebackend.common.response.ApiResponse;
import org.example.queuecarebackend.doctor.dto.DoctorScheduleRequest;
import org.example.queuecarebackend.doctor.dto.DoctorScheduleResponse;
import org.example.queuecarebackend.doctor.dto.ScheduleExceptionRequest;
import org.example.queuecarebackend.doctor.dto.ScheduleExceptionResponse;
import org.example.queuecarebackend.doctor.service.DoctorScheduleManagementService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
public class DoctorScheduleController {
    private final DoctorScheduleManagementService scheduleService;

    public DoctorScheduleController(DoctorScheduleManagementService scheduleService) {
        this.scheduleService = scheduleService;
    }

    @GetMapping("/api/v1/admin/doctors/{doctorId}/schedules")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<List<DoctorScheduleResponse>> list(@PathVariable UUID doctorId) {
        return ApiResponse.success("Lấy lịch khám của bác sĩ thành công", scheduleService.list(doctorId));
    }

    @PostMapping("/api/v1/admin/doctors/{doctorId}/schedules")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<ApiResponse<DoctorScheduleResponse>> create(
            @PathVariable UUID doctorId,
            @Valid @RequestBody DoctorScheduleRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.success("Tạo lịch khám thành công", scheduleService.create(doctorId, request))
        );
    }

    @PutMapping("/api/v1/admin/doctors/{doctorId}/schedules/{scheduleId}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<DoctorScheduleResponse> update(
            @PathVariable UUID doctorId,
            @PathVariable UUID scheduleId,
            @Valid @RequestBody DoctorScheduleRequest request
    ) {
        return ApiResponse.success("Cập nhật lịch khám thành công",
                scheduleService.update(doctorId, scheduleId, request));
    }

    @PatchMapping("/api/v1/admin/doctors/{doctorId}/schedules/{scheduleId}/status")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<DoctorScheduleResponse> changeScheduleStatus(
            @PathVariable UUID doctorId,
            @PathVariable UUID scheduleId,
            @Valid @RequestBody StatusUpdateRequest request
    ) {
        return ApiResponse.success("Cập nhật trạng thái lịch khám thành công",
                scheduleService.changeScheduleStatus(doctorId, scheduleId, request.status()));
    }

    @GetMapping("/api/v1/admin/doctors/{doctorId}/schedule-exceptions")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<List<ScheduleExceptionResponse>> listExceptions(@PathVariable UUID doctorId) {
        return ApiResponse.success("Lấy ngoại lệ lịch khám thành công",
                scheduleService.listExceptions(doctorId));
    }

    @PostMapping("/api/v1/admin/doctors/{doctorId}/schedule-exceptions")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<ApiResponse<ScheduleExceptionResponse>> createException(
            @PathVariable UUID doctorId,
            @Valid @RequestBody ScheduleExceptionRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.success("Tạo ngoại lệ lịch khám thành công",
                        scheduleService.createException(doctorId, request))
        );
    }

    @PutMapping("/api/v1/admin/doctors/{doctorId}/schedule-exceptions/{exceptionId}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<ScheduleExceptionResponse> updateException(
            @PathVariable UUID doctorId,
            @PathVariable UUID exceptionId,
            @Valid @RequestBody ScheduleExceptionRequest request
    ) {
        return ApiResponse.success("Cập nhật ngoại lệ lịch khám thành công",
                scheduleService.updateException(doctorId, exceptionId, request));
    }

    @DeleteMapping("/api/v1/admin/doctors/{doctorId}/schedule-exceptions/{exceptionId}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<Void> deleteException(
            @PathVariable UUID doctorId,
            @PathVariable UUID exceptionId
    ) {
        scheduleService.deleteException(doctorId, exceptionId);
        return ApiResponse.success("Xóa ngoại lệ lịch khám thành công", null);
    }

    @GetMapping("/api/v1/doctors/me/schedules")
    @PreAuthorize("hasAuthority('ROLE_DOCTOR')")
    public ApiResponse<List<DoctorScheduleResponse>> listCurrentDoctorSchedules() {
        return ApiResponse.success("Lấy lịch khám cá nhân thành công",
                scheduleService.listCurrentDoctorSchedules());
    }

    @GetMapping("/api/v1/doctors/me/schedule-exceptions")
    @PreAuthorize("hasAuthority('ROLE_DOCTOR')")
    public ApiResponse<List<ScheduleExceptionResponse>> listCurrentDoctorExceptions() {
        return ApiResponse.success("Lấy ngoại lệ lịch khám cá nhân thành công",
                scheduleService.listCurrentDoctorExceptions());
    }
}

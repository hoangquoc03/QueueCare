package org.example.queuecarebackend.doctor.controller;

import jakarta.validation.Valid;
import org.example.queuecarebackend.common.dto.StatusUpdateRequest;
import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.common.persistence.DiscoveryQuerySupport;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.common.response.ApiResponse;
import org.example.queuecarebackend.common.response.PageResponse;
import org.example.queuecarebackend.doctor.dto.DoctorCreateRequest;
import org.example.queuecarebackend.doctor.dto.DoctorFacilityInput;
import org.example.queuecarebackend.doctor.dto.DoctorFacilityRequest;
import org.example.queuecarebackend.doctor.dto.DoctorFacilityResponse;
import org.example.queuecarebackend.doctor.dto.DoctorResponse;
import org.example.queuecarebackend.doctor.dto.DoctorUpdateRequest;
import org.example.queuecarebackend.doctor.dto.LinkDoctorAccountRequest;
import org.example.queuecarebackend.doctor.service.DoctorManagementService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/doctors")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class DoctorAdminController {
    private final DoctorManagementService doctorService;

    public DoctorAdminController(DoctorManagementService doctorService) {
        this.doctorService = doctorService;
    }

    @GetMapping
    public ApiResponse<PageResponse<DoctorResponse>> list(
            @RequestParam MultiValueMap<String, String> queryParameters
    ) {
        return ApiResponse.success("Lấy danh sách bác sĩ thành công", doctorService.list(
                optionalUuid(single(queryParameters, "facilityId"), "Mã cơ sở y tế"),
                optionalUuid(single(queryParameters, "specialtyId"), "Mã chuyên khoa"),
                optionalStatus(single(queryParameters, "status")),
                single(queryParameters, "keyword"),
                pageable(queryParameters)
        ));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<DoctorResponse>> create(@Valid @RequestBody DoctorCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.success("Tạo hồ sơ bác sĩ thành công", doctorService.create(request))
        );
    }

    @GetMapping("/{id}")
    public ApiResponse<DoctorResponse> get(@PathVariable UUID id) {
        return ApiResponse.success("Lấy hồ sơ bác sĩ thành công", doctorService.get(id));
    }

    @PutMapping("/{id}")
    public ApiResponse<DoctorResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody DoctorUpdateRequest request
    ) {
        return ApiResponse.success("Cập nhật hồ sơ bác sĩ thành công", doctorService.update(id, request));
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<DoctorResponse> changeStatus(
            @PathVariable UUID id,
            @Valid @RequestBody StatusUpdateRequest request
    ) {
        return ApiResponse.success("Cập nhật trạng thái bác sĩ thành công",
                doctorService.changeStatus(id, request.status()));
    }

    @PostMapping("/{id}/account")
    public ApiResponse<DoctorResponse> linkAccount(
            @PathVariable UUID id,
            @Valid @RequestBody LinkDoctorAccountRequest request
    ) {
        return ApiResponse.success("Liên kết tài khoản bác sĩ thành công",
                doctorService.linkAccount(id, request.accountId()));
    }

    @GetMapping("/{id}/facilities")
    public ApiResponse<List<DoctorFacilityResponse>> listAssignments(@PathVariable UUID id) {
        return ApiResponse.success("Lấy danh sách phân công bác sĩ thành công",
                doctorService.listAssignments(id));
    }

    @PostMapping("/{id}/facilities")
    public ResponseEntity<ApiResponse<DoctorFacilityResponse>> addAssignment(
            @PathVariable UUID id,
            @Valid @RequestBody DoctorFacilityRequest request
    ) {
        DoctorFacilityInput input = new DoctorFacilityInput(
                request.facilityId(),
                request.departmentId(),
                request.startDate(),
                request.endDate()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.success("Phân công bác sĩ thành công", doctorService.addAssignment(id, input))
        );
    }

    @PatchMapping("/{id}/facilities/{assignmentId}/status")
    public ApiResponse<DoctorFacilityResponse> changeAssignmentStatus(
            @PathVariable UUID id,
            @PathVariable UUID assignmentId,
            @Valid @RequestBody StatusUpdateRequest request
    ) {
        return ApiResponse.success("Cập nhật trạng thái phân công thành công",
                doctorService.changeAssignmentStatus(id, assignmentId, request.status()));
    }

    private String single(MultiValueMap<String, String> parameters, String name) {
        return DiscoveryQuerySupport.singleValue(parameters.get(name), name);
    }

    private UUID optionalUuid(String value, String label) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(value.trim());
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(label + " không đúng định dạng", HttpStatus.BAD_REQUEST);
        }
    }

    private RecordStatus optionalStatus(String value) {
        if (value == null || value.isBlank() || "ALL".equalsIgnoreCase(value.trim())) {
            return null;
        }
        try {
            return RecordStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BusinessException("Trạng thái bác sĩ không hợp lệ", HttpStatus.BAD_REQUEST);
        }
    }

    private Pageable pageable(MultiValueMap<String, String> parameters) {
        List<String> sortValues = parameters.get("sort");
        String[] helperSort = null;
        if (sortValues != null && !sortValues.isEmpty()) {
            if (sortValues.size() != 1) {
                throw new BusinessException("Chỉ chấp nhận một giá trị sort", HttpStatus.BAD_REQUEST);
            }
            String[] parts = sortValues.get(0).split(",", -1);
            if (parts.length > 2 || !List.of("fullName", "name").contains(parts[0].trim())) {
                throw new BusinessException("Chỉ hỗ trợ sắp xếp theo fullName", HttpStatus.BAD_REQUEST);
            }
            String direction = parts.length == 1 ? "asc" : parts[1].trim().toLowerCase(Locale.ROOT);
            if (!direction.equals("asc") && !direction.equals("desc")) {
                throw new BusinessException("Sort direction không hợp lệ", HttpStatus.BAD_REQUEST);
            }
            helperSort = new String[]{"name," + direction};
        }
        Pageable parsed = DiscoveryQuerySupport.fromRawParameters(
                parameters.get("page"),
                parameters.get("size"),
                helperSort == null ? null : List.of(helperSort)
        );
        Sort.Direction direction = parsed.getSort().getOrderFor("name").getDirection();
        return PageRequest.of(
                parsed.getPageNumber(),
                parsed.getPageSize(),
                Sort.by(new Sort.Order(direction, "fullName"), Sort.Order.asc("id"))
        );
    }
}

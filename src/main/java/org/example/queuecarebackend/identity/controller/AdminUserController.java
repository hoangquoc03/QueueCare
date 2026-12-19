package org.example.queuecarebackend.identity.controller;

import jakarta.validation.Valid;
import org.example.queuecarebackend.common.response.ApiResponse;
import org.example.queuecarebackend.common.response.PageResponse;
import org.example.queuecarebackend.identity.dto.AccountResponse;
import org.example.queuecarebackend.identity.dto.AdminCreateUserRequest;
import org.example.queuecarebackend.identity.dto.AdminUpdateUserRequest;
import org.example.queuecarebackend.identity.dto.ResetPasswordRequest;
import org.example.queuecarebackend.identity.dto.RolesRequest;
import org.example.queuecarebackend.identity.dto.StatusRequest;
import org.example.queuecarebackend.identity.service.AdministrativeUserService;
import org.example.queuecarebackend.identity.query.AdministrativeUserQuerySupport;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import jakarta.servlet.http.HttpServletRequest;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/users")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class AdminUserController {
    private final AdministrativeUserService userService;

    public AdminUserController(AdministrativeUserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public ApiResponse<PageResponse<AccountResponse>> findAll(HttpServletRequest request) {
        return ApiResponse.success(
                "Lấy danh sách người dùng thành công",
                userService.findAll(AdministrativeUserQuerySupport.fromRawParameters(
                        request.getParameterValues("page"),
                        request.getParameterValues("size"),
                        request.getParameterValues("sort")
                ))
        );
    }

    @GetMapping("/{id}")
    public ApiResponse<AccountResponse> findById(@PathVariable UUID id) {
        return ApiResponse.success("Lấy thông tin người dùng thành công", userService.findById(id));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AccountResponse>> create(@Valid @RequestBody AdminCreateUserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.success("Tạo tài khoản thành công", userService.create(request)));
    }

    @PatchMapping("/{id}")
    public ApiResponse<AccountResponse> update(@PathVariable UUID id,
                                               @Valid @RequestBody AdminUpdateUserRequest request) {
        return ApiResponse.success("Cập nhật tài khoản thành công", userService.update(id, request));
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<AccountResponse> updateStatus(@PathVariable UUID id,
                                                     @Valid @RequestBody StatusRequest request) {
        return ApiResponse.success("Cập nhật trạng thái tài khoản thành công",
                userService.updateStatus(id, request));
    }

    @PatchMapping("/{id}/roles")
    public ApiResponse<AccountResponse> updateRoles(@PathVariable UUID id,
                                                    @Valid @RequestBody RolesRequest request) {
        return ApiResponse.success("Cập nhật vai trò thành công", userService.updateRoles(id, request));
    }

    @PostMapping("/{id}/reset-password")
    public ApiResponse<AccountResponse> resetPassword(@PathVariable UUID id,
                                                      @Valid @RequestBody ResetPasswordRequest request) {
        return ApiResponse.success("Đặt lại mật khẩu thành công", userService.resetPassword(id, request));
    }
}

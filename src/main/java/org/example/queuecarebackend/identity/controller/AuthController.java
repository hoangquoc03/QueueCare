package org.example.queuecarebackend.identity.controller;

import jakarta.validation.Valid;
import org.example.queuecarebackend.common.response.ApiResponse;
import org.example.queuecarebackend.identity.dto.AccountResponse;
import org.example.queuecarebackend.identity.dto.ChangePasswordRequest;
import org.example.queuecarebackend.identity.dto.LoginRequest;
import org.example.queuecarebackend.identity.dto.RegisterRequest;
import org.example.queuecarebackend.identity.dto.TokenRequest;
import org.example.queuecarebackend.identity.dto.TokenResponse;
import org.example.queuecarebackend.identity.dto.UpdateProfileRequest;
import org.example.queuecarebackend.identity.service.AuthenticationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthenticationService authenticationService;

    public AuthController(AuthenticationService authenticationService) {
        this.authenticationService = authenticationService;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AccountResponse>> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.success("Đăng ký tài khoản thành công", authenticationService.register(request)));
    }

    @PostMapping("/login")
    public ApiResponse<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.success("Đăng nhập thành công", authenticationService.login(request));
    }

    @PostMapping("/refresh")
    public ApiResponse<TokenResponse> refresh(@Valid @RequestBody TokenRequest request) {
        return ApiResponse.success("Làm mới phiên đăng nhập thành công", authenticationService.refresh(request));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(@Valid @RequestBody TokenRequest request) {
        authenticationService.logout(request);
        return ApiResponse.emptySuccess("Đăng xuất thành công");
    }

    @GetMapping("/me")
    public ApiResponse<AccountResponse> me() {
        return ApiResponse.success("Lấy thông tin tài khoản thành công", authenticationService.me());
    }

    @PatchMapping("/change-password")
    public ApiResponse<AccountResponse> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        return ApiResponse.success("Đổi mật khẩu thành công", authenticationService.changePassword(request));
    }

    @PatchMapping("/me")
    public ApiResponse<AccountResponse> updateProfile(@Valid @RequestBody UpdateProfileRequest request) {
        return ApiResponse.success("Cập nhật hồ sơ thành công", authenticationService.updateProfile(request));
    }
}

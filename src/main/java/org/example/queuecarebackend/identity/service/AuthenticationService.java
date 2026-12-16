package org.example.queuecarebackend.identity.service;

import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.common.exception.DuplicateResourceException;
import org.example.queuecarebackend.common.exception.ResourceNotFoundException;
import org.example.queuecarebackend.identity.dto.AccountResponse;
import org.example.queuecarebackend.identity.dto.ChangePasswordRequest;
import org.example.queuecarebackend.identity.dto.LoginRequest;
import org.example.queuecarebackend.identity.dto.RegisterRequest;
import org.example.queuecarebackend.identity.dto.TokenRequest;
import org.example.queuecarebackend.identity.dto.TokenResponse;
import org.example.queuecarebackend.identity.dto.UpdateProfileRequest;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.entity.AccountStatus;
import org.example.queuecarebackend.identity.entity.RefreshToken;
import org.example.queuecarebackend.identity.repository.AccountRepository;
import org.example.queuecarebackend.identity.repository.RefreshTokenRepository;
import org.example.queuecarebackend.identity.security.JwtService;
import org.example.queuecarebackend.identity.security.SessionRevocationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class AuthenticationService {
    private final AccountRepository accountRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final long refreshTokenDays;
    private final SessionRevocationService sessionRevocationService;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthenticationService(
            AccountRepository accountRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuthorizationService authorizationService,
            AuditService auditService,
            SessionRevocationService sessionRevocationService,
            @Value("${queuecare.jwt.refresh-token-days:7}") long refreshTokenDays
    ) {
        this.accountRepository = accountRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.sessionRevocationService = sessionRevocationService;
        this.refreshTokenDays = refreshTokenDays;
    }

    @Transactional
    public AccountResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (accountRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("Email đã được sử dụng");
        }
        Account account = new Account(
                email,
                passwordEncoder.encode(request.password()),
                request.fullName().trim(),
                normalizeOptional(request.phone())
        );
        account = accountRepository.save(account);
        auditService.record(account.getId(), "ACCOUNT_CREATE", "ACCOUNT", account.getId().toString(),
                "SUCCESS", null, null);
        return toResponse(account);
    }

    @Transactional
    public TokenResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        Account account = accountRepository.findByEmailIgnoreCase(email).orElse(null);
        if (account == null || !passwordEncoder.matches(request.password(), account.getPasswordHash())) {
            auditService.record(null, "LOGIN", "ACCOUNT", email, "FAILURE", null, null);
            throw new BusinessException("Email hoặc mật khẩu không đúng", HttpStatus.UNAUTHORIZED);
        }
        if (account.getStatus() == AccountStatus.INACTIVE
                || account.getStatus() == AccountStatus.LOCKED) {
            auditService.record(account.getId(), "LOGIN", "ACCOUNT", account.getId().toString(),
                    "FAILURE", account.getOrganizationId(), account.getFacilityId());
            throw new BusinessException("Tài khoản không thể đăng nhập", HttpStatus.UNAUTHORIZED);
        }
        if (account.getStatus() == AccountStatus.PENDING_VERIFICATION) {
            auditService.record(account.getId(), "LOGIN", "ACCOUNT", account.getId().toString(),
                    "FAILURE", account.getOrganizationId(), account.getFacilityId());
            throw new BusinessException("Tài khoản đang chờ xác minh", HttpStatus.FORBIDDEN);
        }
        auditService.record(account.getId(), "LOGIN", "ACCOUNT", account.getId().toString(),
                "SUCCESS", account.getOrganizationId(), account.getFacilityId());
        return issueTokens(account);
    }

    @Transactional
    public TokenResponse refresh(TokenRequest request) {
        String hash = hashRefreshToken(request.refreshToken());
        RefreshToken stored = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new BusinessException("Refresh token không hợp lệ", HttpStatus.UNAUTHORIZED));
        if (!stored.isUsable()) {
            throw new BusinessException("Refresh token đã bị thu hồi hoặc hết hạn", HttpStatus.UNAUTHORIZED);
        }
        stored.revoke();
        Account account = stored.getAccount();
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new BusinessException("Tài khoản không ở trạng thái hoạt động", HttpStatus.UNAUTHORIZED);
        }
        return issueTokens(account);
    }

    @Transactional
    public void logout(TokenRequest request) {
        Account account = authorizationService.currentAccount();
        String hash = hashRefreshToken(request.refreshToken());
        refreshTokenRepository.findByTokenHash(hash).ifPresent(RefreshToken::revoke);
        refreshTokenRepository.revokeAllForAccount(account);
        sessionRevocationService.revokeAccountSessions(account.getId());
        auditService.record(account.getId(), "LOGOUT", "ACCOUNT", account.getId().toString(),
                "SUCCESS", account.getOrganizationId(), account.getFacilityId());
    }

    @Transactional
    public AccountResponse changePassword(ChangePasswordRequest request) {
        UUID accountId = authorizationService.currentAccount().getId();
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản"));
        if (!passwordEncoder.matches(request.currentPassword(), account.getPasswordHash())) {
            throw new BusinessException("Mật khẩu hiện tại không đúng", HttpStatus.BAD_REQUEST);
        }
        account.changePassword(passwordEncoder.encode(request.newPassword()));
        refreshTokenRepository.revokeAllForAccount(account);
        sessionRevocationService.revokeAccountSessions(account.getId());
        auditService.record(account.getId(), "PASSWORD_CHANGE", "ACCOUNT", account.getId().toString(),
                "SUCCESS", account.getOrganizationId(), account.getFacilityId());
        return toResponse(account);
    }

    @Transactional(readOnly = true)
    public AccountResponse me() {
        return toResponse(authorizationService.currentAccount());
    }

    @Transactional
    public AccountResponse updateProfile(UpdateProfileRequest request) {
        UUID accountId = authorizationService.currentAccount().getId();
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản"));
        account.updateProfile(request.fullName().trim(), normalizeOptional(request.phone()));
        auditService.record(account.getId(), "PROFILE_UPDATE", "ACCOUNT",
                account.getId().toString(), "SUCCESS",
                account.getOrganizationId(), account.getFacilityId());
        return toResponse(account);
    }

    private TokenResponse issueTokens(Account account) {
        String rawRefreshToken = randomToken();
        RefreshToken refreshToken = new RefreshToken(
                account,
                hashRefreshToken(rawRefreshToken),
                Instant.now().plusSeconds(refreshTokenDays * 86400)
        );
        refreshTokenRepository.save(refreshToken);
        String accessToken = jwtService.generateAccessToken(account);
        return new TokenResponse(accessToken, rawRefreshToken, "Bearer", jwtService.getAccessTokenSeconds());
    }

    private String randomToken() {
        byte[] bytes = new byte[48];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hashRefreshToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(hash.length * 2);
            for (byte value : hash) {
                result.append(String.format("%02x", value));
            }
            return result.toString();
        } catch (Exception exception) {
            throw new IllegalStateException("Không thể bảo vệ refresh token", exception);
        }
    }

    private AccountResponse toResponse(Account account) {
        return new AccountResponse(
                account.getId(), account.getEmail(), account.getFullName(), account.getPhone(),
                account.getStatus(), Set.copyOf(account.getRoles()), account.getAdminScope(),
                account.getOrganizationId(), account.getFacilityId(),
                account.getCreatedAt(), account.getUpdatedAt()
        );
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeOptional(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }
}

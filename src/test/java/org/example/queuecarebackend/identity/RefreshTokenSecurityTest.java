package org.example.queuecarebackend.identity;

import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.identity.dto.TokenRequest;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountStatus;
import org.example.queuecarebackend.identity.entity.RefreshToken;
import org.example.queuecarebackend.identity.repository.AccountRepository;
import org.example.queuecarebackend.identity.repository.RefreshTokenRepository;
import org.example.queuecarebackend.identity.security.JwtService;
import org.example.queuecarebackend.identity.service.AuditService;
import org.example.queuecarebackend.identity.service.AuthenticationService;
import org.example.queuecarebackend.identity.service.AuthorizationService;
import org.example.queuecarebackend.identity.security.SessionRevocationService;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RefreshTokenSecurityTest {
    @Test
    void revokedRefreshTokenCannotBeReplayed() {
        AccountRepository accountRepository = mock(AccountRepository.class);
        RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        JwtService jwtService = mock(JwtService.class);
        AuthorizationService authorizationService = mock(AuthorizationService.class);
        AuditService auditService = mock(AuditService.class);
        SessionRevocationService sessionRevocationService = mock(SessionRevocationService.class);
        AuthenticationService service = new AuthenticationService(
                accountRepository, refreshTokenRepository, passwordEncoder,
                jwtService, authorizationService, auditService, sessionRevocationService, 7
        );

        Account account = new Account("user@example.com", "hash", "User", null);
        account.changeStatus(AccountStatus.ACTIVE);
        RefreshToken stored = new RefreshToken(account, "hash", Instant.now().plusSeconds(3600));
        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(stored));
        when(jwtService.generateAccessToken(account)).thenReturn("access-token");
        when(jwtService.getAccessTokenSeconds()).thenReturn(900L);

        service.refresh(new TokenRequest("one-time-refresh-token"));

        assertThatThrownBy(() -> service.refresh(new TokenRequest("one-time-refresh-token")))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Refresh token đã bị thu hồi hoặc hết hạn");
    }
}

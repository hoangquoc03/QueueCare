package org.example.queuecarebackend.identity;

import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.identity.dto.ChangePasswordRequest;
import org.example.queuecarebackend.identity.dto.LoginRequest;
import org.example.queuecarebackend.identity.dto.UpdateProfileRequest;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountStatus;
import org.example.queuecarebackend.identity.entity.RefreshToken;
import org.example.queuecarebackend.identity.repository.AccountRepository;
import org.example.queuecarebackend.identity.repository.RefreshTokenRepository;
import org.example.queuecarebackend.identity.security.JwtService;
import org.example.queuecarebackend.identity.security.SessionRevocationService;
import org.example.queuecarebackend.identity.service.AuthenticationService;
import org.example.queuecarebackend.identity.service.AuditService;
import org.example.queuecarebackend.identity.service.AuthorizationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.datasource.url=jdbc:h2:mem:authentication-password;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false"
})
@Import(AuthenticationPasswordPersistenceTest.TestConfig.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AuthenticationPasswordPersistenceTest {
    private static final String OLD_PASSWORD = "Old-Test-Password-123";
    private static final String NEW_PASSWORD = "New-Test-Password-456";
    private static final String RAW_REFRESH_TOKEN = "old-test-refresh-token";

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AuthenticationService authenticationService;

    @Autowired
    private AuthorizationService authorizationService;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private SessionRevocationService sessionRevocationService;

    @Test
    void changePasswordPersistsHashAndInvalidatesPreviousCredentialsAndSessions() throws Exception {
        Account account = createAccount(OLD_PASSWORD);
        when(authorizationService.currentAccount()).thenReturn(account);
        when(jwtService.generateAccessToken(any(Account.class))).thenReturn("test-access-token");
        when(jwtService.getAccessTokenSeconds()).thenReturn(900L);

        Instant oldSessionIssuedAt = Instant.now().minusSeconds(10);
        RefreshToken oldRefreshToken = refreshTokenRepository.saveAndFlush(new RefreshToken(
                account,
                hash(RAW_REFRESH_TOKEN),
                Instant.now().plusSeconds(3600)
        ));

        authenticationService.changePassword(new ChangePasswordRequest(OLD_PASSWORD, NEW_PASSWORD));

        Account reloaded = accountRepository.findById(account.getId()).orElseThrow();
        assertThat(passwordEncoder.matches(NEW_PASSWORD, reloaded.getPasswordHash())).isTrue();
        assertThat(passwordEncoder.matches(OLD_PASSWORD, reloaded.getPasswordHash())).isFalse();
        assertThat(authenticationService.login(new LoginRequest(account.getEmail(), NEW_PASSWORD))).isNotNull();
        assertThatThrownBy(() -> authenticationService.login(new LoginRequest(account.getEmail(), OLD_PASSWORD)))
                .isInstanceOf(BusinessException.class);
        assertThat(refreshTokenRepository.findById(oldRefreshToken.getId()).orElseThrow().isRevoked()).isTrue();
        assertThat(sessionRevocationService.isTokenCurrent(account.getId(), oldSessionIssuedAt)).isFalse();
    }

    @Test
    void incorrectCurrentPasswordLeavesPersistedPasswordAndSessionsUnchanged() {
        Account account = createAccount(OLD_PASSWORD);
        when(authorizationService.currentAccount()).thenReturn(account);
        Instant oldSessionIssuedAt = Instant.now().minusSeconds(10);

        assertThatThrownBy(() -> authenticationService.changePassword(
                new ChangePasswordRequest("Incorrect-Test-Password", NEW_PASSWORD)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Mật khẩu hiện tại không đúng");

        Account reloaded = accountRepository.findById(account.getId()).orElseThrow();
        assertThat(passwordEncoder.matches(OLD_PASSWORD, reloaded.getPasswordHash())).isTrue();
        assertThat(passwordEncoder.matches(NEW_PASSWORD, reloaded.getPasswordHash())).isFalse();
        assertThat(sessionRevocationService.isTokenCurrent(account.getId(), oldSessionIssuedAt)).isTrue();
    }

    @Test
    void updateProfilePersistsChangesFromDetachedPrincipalAccount() {
        Account account = createAccount(OLD_PASSWORD);
        when(authorizationService.currentAccount()).thenReturn(account);

        authenticationService.updateProfile(new UpdateProfileRequest("Updated Test User", null));

        Optional<Account> reloaded = accountRepository.findById(account.getId());
        assertThat(reloaded).isPresent();
        assertThat(reloaded.orElseThrow().getFullName()).isEqualTo("Updated Test User");
    }

    private Account createAccount(String rawPassword) {
        String email = "password-test-" + UUID.randomUUID() + "@example.com";
        Account account = new Account(email, passwordEncoder.encode(rawPassword), "Test User", null);
        account.changeStatus(AccountStatus.ACTIVE);
        return accountRepository.saveAndFlush(account);
    }

    private String hash(String value) throws Exception {
        byte[] bytes = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(bytes);
    }

    @TestConfiguration
    static class TestConfig {
        @Bean
        @Primary
        AuthorizationService authorizationService() {
            return mock(AuthorizationService.class);
        }

        @Bean
        @Primary
        JwtService jwtService() {
            return mock(JwtService.class);
        }

        @Bean
        @Primary
        AuditService auditService() {
            return mock(AuditService.class);
        }
    }
}

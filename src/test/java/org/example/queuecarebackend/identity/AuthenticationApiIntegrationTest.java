package org.example.queuecarebackend.identity;

import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.entity.AccountStatus;
import org.example.queuecarebackend.identity.entity.RefreshToken;
import org.example.queuecarebackend.identity.repository.AccountRepository;
import org.example.queuecarebackend.identity.repository.RefreshTokenRepository;
import org.example.queuecarebackend.identity.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@org.springframework.test.context.ContextConfiguration(initializers = org.example.queuecarebackend.testsupport.H2DatasourceIsolationGuard.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "spring.datasource.url=jdbc:h2:mem:authentication-api;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "queuecare.jwt.secret=test-only-authentication-api-secret"
})
@AutoConfigureMockMvc
@Transactional
class AuthenticationApiIntegrationTest {
    private static final String OLD_PASSWORD = "Old-Test-Password-123";
    private static final String NEW_PASSWORD = "New-Test-Password-456";
    private static final String AUTH = "/api/v1/auth";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private EntityManager entityManager;

    private Account owner;

    @BeforeEach
    void createActiveAccount() {
        owner = createAccount("auth-owner", OLD_PASSWORD, AccountStatus.ACTIVE);
    }

    @Test
    void refreshRotatesTokenAndLogoutRevokesRefreshAndAccessSessions() throws Exception {
        String loginBody = successfulBody(post(AUTH + "/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginRequest(owner.getEmail(), OLD_PASSWORD)));
        String oldAccessToken = JsonPath.read(loginBody, "$.data.accessToken");
        String oldRefreshToken = JsonPath.read(loginBody, "$.data.refreshToken");

        String refreshBody = successfulBody(post(AUTH + "/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(tokenRequest(oldRefreshToken)));
        String currentAccessToken = JsonPath.read(refreshBody, "$.data.accessToken");
        String currentRefreshToken = JsonPath.read(refreshBody, "$.data.refreshToken");
        assertThat(String.valueOf((Object) JsonPath.read(refreshBody, "$.data.tokenType"))).isEqualTo("Bearer");

        entityManager.flush();
        entityManager.clear();
        mockMvc.perform(post(AUTH + "/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tokenRequest(oldRefreshToken)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));

        entityManager.clear();
        mockMvc.perform(post(AUTH + "/logout")
                        .header("Authorization", bearer(currentAccessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tokenRequest(currentRefreshToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").value(org.hamcrest.Matchers.nullValue()));

        entityManager.flush();
        entityManager.clear();
        mockMvc.perform(get(AUTH + "/me")
                        .header("Authorization", bearer(currentAccessToken)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get(AUTH + "/me")
                        .header("Authorization", bearer(oldAccessToken)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post(AUTH + "/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tokenRequest(currentRefreshToken)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expiredAndUnknownRefreshTokensAreRejected() throws Exception {
        String expiredRawToken = "expired-test-refresh-" + UUID.randomUUID();
        refreshTokenRepository.saveAndFlush(new RefreshToken(
                owner,
                tokenHash(expiredRawToken),
                Instant.now().minusSeconds(60)
        ));

        mockMvc.perform(post(AUTH + "/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tokenRequest(expiredRawToken)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(post(AUTH + "/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tokenRequest("unknown-test-refresh-token")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void refreshRejectsTokensForInactiveAccountsAndProtectedRoutesRejectDeletedAccounts() throws Exception {
        Account inactive = createAccount("auth-inactive", OLD_PASSWORD, AccountStatus.INACTIVE);
        String inactiveRawToken = "inactive-test-refresh-" + UUID.randomUUID();
        refreshTokenRepository.saveAndFlush(new RefreshToken(
                inactive,
                tokenHash(inactiveRawToken),
                Instant.now().plusSeconds(3600)
        ));

        mockMvc.perform(post(AUTH + "/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tokenRequest(inactiveRawToken)))
                .andExpect(status().isUnauthorized());

        String deletedAccountToken = jwtService.generateAccessToken(owner);
        accountRepository.delete(owner);
        accountRepository.flush();
        entityManager.clear();
        mockMvc.perform(get(AUTH + "/me")
                        .header("Authorization", bearer(deletedAccountToken)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void changePasswordPersistsNewPasswordAndRejectsOldCredentialsAndAccessSession() throws Exception {
        Account other = createAccount("auth-other", OLD_PASSWORD, AccountStatus.ACTIVE);
        String oldAccessToken = jwtService.generateAccessToken(owner);

        mockMvc.perform(patch(AUTH + "/change-password")
                        .header("Authorization", bearer(oldAccessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + OLD_PASSWORD
                                + "\",\"newPassword\":\"" + NEW_PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        entityManager.flush();
        entityManager.clear();
        Account reloaded = accountRepository.findById(owner.getId()).orElseThrow();
        Account unchangedOther = accountRepository.findById(other.getId()).orElseThrow();
        assertThat(passwordEncoder.matches(NEW_PASSWORD, reloaded.getPasswordHash())).isTrue();
        assertThat(passwordEncoder.matches(OLD_PASSWORD, reloaded.getPasswordHash())).isFalse();
        assertThat(passwordEncoder.matches(OLD_PASSWORD, unchangedOther.getPasswordHash())).isTrue();

        mockMvc.perform(get(AUTH + "/me")
                        .header("Authorization", bearer(oldAccessToken)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post(AUTH + "/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginRequest(owner.getEmail(), OLD_PASSWORD)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post(AUTH + "/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginRequest(owner.getEmail(), NEW_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void incorrectCurrentPasswordAndInvalidPasswordBodyDoNotChangeCredentials() throws Exception {
        String accessToken = jwtService.generateAccessToken(owner);

        mockMvc.perform(patch(AUTH + "/change-password")
                        .header("Authorization", bearer(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Incorrect-Test-Password\","
                                + "\"newPassword\":\"" + NEW_PASSWORD + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(patch(AUTH + "/change-password")
                        .header("Authorization", bearer(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + OLD_PASSWORD + "\",\"newPassword\":\"short\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors").isNotEmpty());

        entityManager.clear();
        Account reloaded = accountRepository.findById(owner.getId()).orElseThrow();
        assertThat(passwordEncoder.matches(OLD_PASSWORD, reloaded.getPasswordHash())).isTrue();
        assertThat(passwordEncoder.matches(NEW_PASSWORD, reloaded.getPasswordHash())).isFalse();
    }

    @Test
    void profileUpdateIsBoundToAuthenticatedAccountAndDoesNotExposePasswordHash() throws Exception {
        Account other = createAccount("auth-profile-other", OLD_PASSWORD, AccountStatus.ACTIVE);
        String token = jwtService.generateAccessToken(owner);

        String response = successfulBody(patch(AUTH + "/me")
                .header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"Updated Owner\",\"phone\":\"0900000042\"}"));
        assertThat(response).doesNotContain("passwordHash");
        assertThat(String.valueOf((Object) JsonPath.read(response, "$.data.fullName")))
                .isEqualTo("Updated Owner");
        assertThat(String.valueOf((Object) JsonPath.read(response, "$.data.phone")))
                .isEqualTo("0900000042");

        entityManager.flush();
        entityManager.clear();
        assertThat(accountRepository.findById(owner.getId()).orElseThrow().getFullName())
                .isEqualTo("Updated Owner");
        assertThat(accountRepository.findById(other.getId()).orElseThrow().getFullName())
                .isEqualTo("Test User");
    }

    @Test
    void authenticationRoutesRejectAnonymousInvalidTokensAndInvalidBodies() throws Exception {
        mockMvc.perform(get(AUTH + "/me"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get(AUTH + "/me").header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post(AUTH + "/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
        mockMvc.perform(patch(AUTH + "/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Unauthorized\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch(AUTH + "/change-password")
                        .header("Authorization", bearer(jwtService.generateAccessToken(owner)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + OLD_PASSWORD + "\",\"newPassword\":\"short\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(AUTH + "/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tokenRequest("valid-shaped-refresh-token")))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post(AUTH + "/logout")
                        .header("Authorization", bearer(jwtService.generateAccessToken(owner)))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch(AUTH + "/me")
                        .header("Authorization", bearer(jwtService.generateAccessToken(owner)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    private Account createAccount(String prefix, String rawPassword, AccountStatus status) {
        Account account = new Account(
                prefix + "-" + UUID.randomUUID() + "@example.test",
                passwordEncoder.encode(rawPassword),
                "Test User",
                null
        );
        account.setRoles(Set.of(AccountRole.ROLE_USER));
        account.changeStatus(status);
        return accountRepository.saveAndFlush(account);
    }

    private String successfulBody(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request)
            throws Exception {
        return mockMvc.perform(request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private String tokenRequest(String refreshToken) {
        return "{\"refreshToken\":\"" + refreshToken + "\"}";
    }

    private String loginRequest(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }

    private String tokenHash(String token) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(token.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest);
    }
}

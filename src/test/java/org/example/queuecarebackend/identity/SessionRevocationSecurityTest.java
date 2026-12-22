package org.example.queuecarebackend.identity;

import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.entity.AccountStatus;
import org.example.queuecarebackend.identity.repository.AccountRepository;
import org.example.queuecarebackend.identity.security.JwtService;
import org.example.queuecarebackend.identity.security.SessionRevocationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@org.springframework.test.context.ContextConfiguration(initializers = org.example.queuecarebackend.testsupport.H2DatasourceIsolationGuard.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "spring.datasource.url=jdbc:h2:mem:session-revocation;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false"
})
@AutoConfigureMockMvc
class SessionRevocationSecurityTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private SessionRevocationService sessionRevocationService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void revocationPersistsAndRejectsExistingAccessToken() throws Exception {
        Account account = new Account(
                "session-test-" + UUID.randomUUID() + "@example.test",
                "test-only-hash",
                "Session Test Account",
                null
        );
        account.changeStatus(AccountStatus.ACTIVE);
        account.setRoles(Set.of(AccountRole.ROLE_USER));
        account = accountRepository.saveAndFlush(account);
        String oldAccessToken = jwtService.generateAccessToken(account);

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + oldAccessToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        sessionRevocationService.revokeAccountSessions(account.getId());

        Account reloaded = accountRepository.findById(account.getId()).orElseThrow();
        assertThat(reloaded.getSessionVersion()).isEqualTo(1L);
        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + oldAccessToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());

        String freshAccessToken = jwtService.generateAccessToken(reloaded);
        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + freshAccessToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }
}

package org.example.queuecarebackend.identity;

import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.identity.dto.LoginRequest;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountStatus;
import org.example.queuecarebackend.identity.repository.AccountRepository;
import org.example.queuecarebackend.identity.repository.AuditRecordRepository;
import org.example.queuecarebackend.identity.service.AuthenticationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@org.springframework.test.context.ContextConfiguration(initializers = org.example.queuecarebackend.testsupport.H2DatasourceIsolationGuard.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.datasource.url=jdbc:h2:mem:failed-login-audit;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false"
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class FailedLoginAuditIntegrationTest {
    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private AuditRecordRepository auditRecordRepository;

    @Autowired
    private AuthenticationService authenticationService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void failedLoginAuditSurvivesAuthenticationTransactionRollback() {
        String email = "failed-login-" + UUID.randomUUID() + "@example.test";
        Account account = new Account(email, passwordEncoder.encode("test-only-password"),
                "Test Account", null);
        account.changeStatus(AccountStatus.ACTIVE);
        accountRepository.saveAndFlush(account);

        assertThatThrownBy(() -> authenticationService.login(new LoginRequest(email, "wrong-test-password")))
                .isInstanceOf(BusinessException.class);

        assertThat(auditRecordRepository.countByActionAndResultAndResourceId(
                "LOGIN", "FAILURE", email
        )).isEqualTo(1);
    }
}

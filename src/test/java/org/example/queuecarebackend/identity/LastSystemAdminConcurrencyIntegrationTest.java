package org.example.queuecarebackend.identity;

import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.identity.dto.StatusRequest;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.entity.AccountStatus;
import org.example.queuecarebackend.identity.entity.AdminScope;
import org.example.queuecarebackend.identity.repository.AccountRepository;
import org.example.queuecarebackend.identity.security.AccountPrincipal;
import org.example.queuecarebackend.identity.service.AdministrativeUserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.datasource.url=jdbc:h2:mem:last-admin-concurrency;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false"
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class LastSystemAdminConcurrencyIntegrationTest {
    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private AdministrativeUserService administrativeUserService;

    @Test
    void simultaneousDeactivationCannotRemoveBothActiveSystemAdmins() throws Exception {
        Account firstAdmin = createSystemAdmin();
        Account secondAdmin = createSystemAdmin();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Future<Boolean> firstRequest = executor.submit(() ->
                    deactivate(firstAdmin, secondAdmin.getId(), ready, start));
            Future<Boolean> secondRequest = executor.submit(() ->
                    deactivate(secondAdmin, firstAdmin.getId(), ready, start));

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            List<Boolean> outcomes = List.of(
                    firstRequest.get(15, TimeUnit.SECONDS),
                    secondRequest.get(15, TimeUnit.SECONDS)
            );

            assertThat(outcomes).containsExactlyInAnyOrder(true, false);
            assertThat(accountRepository.findAll().stream()
                    .filter(account -> account.getStatus() == AccountStatus.ACTIVE)
                    .filter(account -> account.getAdminScope() == AdminScope.SYSTEM)
                    .filter(account -> account.getRoles().contains(AccountRole.ROLE_ADMIN))
                    .count()).isEqualTo(1);
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    private boolean deactivate(
            Account actor,
            UUID targetId,
            CountDownLatch ready,
            CountDownLatch start
    ) throws InterruptedException {
        AccountPrincipal principal = new AccountPrincipal(actor);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities())
        );
        ready.countDown();
        try {
            if (!start.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Concurrent test did not start");
            }
            administrativeUserService.updateStatus(targetId, new StatusRequest(AccountStatus.INACTIVE));
            return true;
        } catch (BusinessException expected) {
            return false;
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private Account createSystemAdmin() {
        Account account = new Account(
                "last-admin-" + UUID.randomUUID() + "@example.test",
                "test-only-hash",
                "Test System Administrator",
                null
        );
        account.changeStatus(AccountStatus.ACTIVE);
        account.setRoles(Set.of(AccountRole.ROLE_ADMIN));
        account.assignAdminScope(AdminScope.SYSTEM, null, null);
        return accountRepository.saveAndFlush(account);
    }
}

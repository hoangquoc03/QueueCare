package org.example.queuecarebackend.identity;

import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.identity.dto.RolesRequest;
import org.example.queuecarebackend.identity.dto.StatusRequest;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.entity.AccountStatus;
import org.example.queuecarebackend.identity.entity.AdminScope;
import org.example.queuecarebackend.identity.repository.AccountRepository;
import org.example.queuecarebackend.identity.security.AccountPrincipal;
import org.example.queuecarebackend.identity.service.AdministrativeUserService;
import org.example.queuecarebackend.organization.entity.Organization;
import org.example.queuecarebackend.organization.repository.OrganizationRepository;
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

@org.springframework.test.context.ContextConfiguration(initializers = org.example.queuecarebackend.testsupport.H2DatasourceIsolationGuard.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.datasource.url=jdbc:h2:mem:last-admin-concurrency;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "queuecare.bootstrap-system-admin.email=",
        "queuecare.bootstrap-system-admin.password="
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class LastSystemAdminConcurrencyIntegrationTest {
    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private AdministrativeUserService administrativeUserService;

    @Test
    void concurrentStatusRoleAndScopeTransitionsPreserveActiveSystemAdminInvariant() throws Exception {
        Account firstAdmin = createSystemAdmin();
        Account secondAdmin = createSystemAdmin();
        Organization organization = organizationRepository.saveAndFlush(
                new Organization("Last Admin Concurrency Organization", null, null)
        );

        assertSingleTransitionWins(firstAdmin, secondAdmin, Transition.DEMOTE, Transition.DEMOTE,
                organization.getId());
        resetAdminsToSystem(firstAdmin.getId(), secondAdmin.getId());

        assertSingleTransitionWins(firstAdmin, secondAdmin, Transition.MOVE_TO_ORGANIZATION,
                Transition.MOVE_TO_ORGANIZATION, organization.getId());
        resetAdminsToSystem(firstAdmin.getId(), secondAdmin.getId());

        assertSingleTransitionWins(firstAdmin, secondAdmin, Transition.DEACTIVATE,
                Transition.MOVE_TO_ORGANIZATION, organization.getId());
    }

    private void assertSingleTransitionWins(
            Account firstAdmin,
            Account secondAdmin,
            Transition firstTransition,
            Transition secondTransition,
            UUID organizationId
    ) throws Exception {
        Account firstActor = accountRepository.findById(firstAdmin.getId()).orElseThrow();
        Account secondActor = accountRepository.findById(secondAdmin.getId()).orElseThrow();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Future<Boolean> firstRequest = executor.submit(() ->
                    transition(firstActor, secondActor.getId(), firstTransition, organizationId, ready, start));
            Future<Boolean> secondRequest = executor.submit(() ->
                    transition(secondActor, firstActor.getId(), secondTransition, organizationId, ready, start));

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            List<Boolean> outcomes = List.of(
                    firstRequest.get(15, TimeUnit.SECONDS),
                    secondRequest.get(15, TimeUnit.SECONDS)
            );

            assertThat(outcomes).containsExactlyInAnyOrder(true, false);
            assertThat(activeSystemAdminCount()).isGreaterThanOrEqualTo(1);
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    private boolean transition(
            Account actor,
            UUID targetId,
            Transition transition,
            UUID organizationId,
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
            switch (transition) {
                case DEACTIVATE -> administrativeUserService.updateStatus(
                        targetId, new StatusRequest(AccountStatus.INACTIVE)
                );
                case DEMOTE -> administrativeUserService.updateRoles(
                        targetId, new RolesRequest(Set.of(AccountRole.ROLE_USER), null, null, null)
                );
                case MOVE_TO_ORGANIZATION -> administrativeUserService.updateRoles(
                        targetId,
                        new RolesRequest(
                                Set.of(AccountRole.ROLE_ADMIN),
                                AdminScope.ORGANIZATION,
                                organizationId,
                                null
                        )
                );
            }
            return true;
        } catch (BusinessException expected) {
            return false;
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private void resetAdminsToSystem(UUID firstAdminId, UUID secondAdminId) {
        List<Account> admins = List.of(
                accountRepository.findById(firstAdminId).orElseThrow(),
                accountRepository.findById(secondAdminId).orElseThrow()
        );
        for (Account admin : admins) {
            admin.setRoles(Set.of(AccountRole.ROLE_ADMIN));
            admin.assignAdminScope(AdminScope.SYSTEM, null, null);
            admin.changeStatus(AccountStatus.ACTIVE);
        }
        accountRepository.saveAllAndFlush(admins);
        assertThat(activeSystemAdminCount()).isEqualTo(2);
    }

    private long activeSystemAdminCount() {
        return accountRepository.findAll().stream()
                .filter(account -> account.getStatus() == AccountStatus.ACTIVE)
                .filter(account -> account.getAdminScope() == AdminScope.SYSTEM)
                .filter(account -> account.getRoles().contains(AccountRole.ROLE_ADMIN))
                .count();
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

    private enum Transition {
        DEACTIVATE,
        DEMOTE,
        MOVE_TO_ORGANIZATION
    }
}

package org.example.queuecarebackend.identity;

import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.entity.AdminScope;
import org.example.queuecarebackend.identity.repository.AccountRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BootstrapSystemAdminTest {
    @Test
    void configurationAndRunnerUseDistinctBeanNames() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(AccountRepository.class, () -> mock(AccountRepository.class));
            context.registerBean(PasswordEncoder.class, () -> mock(PasswordEncoder.class));
            context.register(BootstrapSystemAdmin.class);
            context.refresh();

            assertThat(context.getBeanNamesForType(CommandLineRunner.class))
                    .containsExactly("bootstrapSystemAdminRunner");
        }
    }

    @Test
    void existingConfiguredAccountIsNotModifiedOrRecreated() throws Exception {
        AccountRepository accountRepository = mock(AccountRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        when(accountRepository.existsByEmailIgnoreCase("admin@example.com")).thenReturn(true);

        CommandLineRunner runner = new BootstrapSystemAdmin().bootstrapSystemAdminRunner(
                accountRepository,
                passwordEncoder,
                "Admin@Example.com",
                "a-configured-password"
        );
        runner.run();

        verify(accountRepository).existsByEmailIgnoreCase("admin@example.com");
        verify(accountRepository, never()).save(any(Account.class));
        verify(passwordEncoder, never()).encode(any(CharSequence.class));
    }

    @Test
    void createsConfiguredSystemAdminOnlyWhenEmailIsAbsent() throws Exception {
        AccountRepository accountRepository = mock(AccountRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        when(accountRepository.existsByEmailIgnoreCase("admin@example.com")).thenReturn(false);
        when(passwordEncoder.encode("a-configured-password")).thenReturn("encoded-password");
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CommandLineRunner runner = new BootstrapSystemAdmin().bootstrapSystemAdminRunner(
                accountRepository,
                passwordEncoder,
                "Admin@Example.com",
                "a-configured-password"
        );
        runner.run();

        ArgumentCaptor<Account> captor = ArgumentCaptor.forClass(Account.class);
        verify(accountRepository).save(captor.capture());
        Account created = captor.getValue();
        assertThat(created.getEmail()).isEqualTo("admin@example.com");
        assertThat(created.getPasswordHash()).isEqualTo("encoded-password");
        assertThat(created.getRoles()).containsExactlyInAnyOrder(
                AccountRole.ROLE_USER,
                AccountRole.ROLE_ADMIN
        );
        assertThat(created.getAdminScope()).isEqualTo(AdminScope.SYSTEM);
        verify(accountRepository).existsByEmailIgnoreCase("admin@example.com");
    }
}

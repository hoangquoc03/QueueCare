package org.example.queuecarebackend.identity;

import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.entity.AccountStatus;
import org.example.queuecarebackend.identity.entity.AdminScope;
import org.example.queuecarebackend.identity.repository.AccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Locale;
import java.util.Set;

@Configuration
public class BootstrapSystemAdmin {
    private static final Logger log = LoggerFactory.getLogger(BootstrapSystemAdmin.class);

    @Bean
    public CommandLineRunner bootstrapSystemAdminRunner(
            AccountRepository accountRepository,
            PasswordEncoder passwordEncoder,
            @Value("${queuecare.bootstrap-system-admin.email:}") String email,
            @Value("${queuecare.bootstrap-system-admin.password:}") String password
    ) {
        return args -> {
            if (email == null || email.isBlank() || password == null || password.isBlank()) {
                return;
            }
            if (password.length() < 10) {
                throw new IllegalStateException(
                        "QUEUECARE_BOOTSTRAP_SYSTEM_ADMIN_PASSWORD must contain at least 10 characters");
            }
            String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
            if (accountRepository.existsByEmailIgnoreCase(normalizedEmail)) {
                return;
            }
            Account account = new Account(
                    normalizedEmail,
                    passwordEncoder.encode(password),
                    "System Administrator",
                    null
            );
            account.changeStatus(AccountStatus.ACTIVE);
            account.setRoles(Set.of(AccountRole.ROLE_USER, AccountRole.ROLE_ADMIN));
            account.assignAdminScope(AdminScope.SYSTEM, null, null);
            accountRepository.save(account);
            log.info("Created bootstrap SYSTEM administrator for {}", normalizedEmail);
        };
    }
}

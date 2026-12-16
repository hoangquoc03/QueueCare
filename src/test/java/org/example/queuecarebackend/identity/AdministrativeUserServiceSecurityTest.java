package org.example.queuecarebackend.identity;

import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.identity.dto.AdminCreateUserRequest;
import org.example.queuecarebackend.identity.dto.RolesRequest;
import org.example.queuecarebackend.identity.dto.StatusRequest;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.entity.AccountStatus;
import org.example.queuecarebackend.identity.entity.AdminScope;
import org.example.queuecarebackend.identity.repository.AccountRepository;
import org.example.queuecarebackend.identity.repository.RefreshTokenRepository;
import org.example.queuecarebackend.identity.service.AdministrativeUserService;
import org.example.queuecarebackend.identity.service.AuditService;
import org.example.queuecarebackend.identity.service.AuthorizationService;
import org.example.queuecarebackend.identity.security.SessionRevocationService;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AdministrativeUserServiceSecurityTest {
    private final AccountRepository accountRepository = mock(AccountRepository.class);
    private final RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final AuthorizationService authorizationService = mock(AuthorizationService.class);
    private final AuditService auditService = mock(AuditService.class);
    private final SessionRevocationService sessionRevocationService = mock(SessionRevocationService.class);
    private final AdministrativeUserService service = new AdministrativeUserService(
            accountRepository, refreshTokenRepository, passwordEncoder,
            authorizationService, auditService, sessionRevocationService
    );

    @Test
    void organizationAdminCreatingUserCannotGrantAdminRole() {
        UUID organizationId = UUID.randomUUID();
        Account actor = organizationAdmin(organizationId);
        when(authorizationService.currentAccount()).thenReturn(actor);
        when(passwordEncoder.encode("QueueCare123!")).thenReturn("encoded");
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> {
            Account account = invocation.getArgument(0);
            setId(account, UUID.randomUUID());
            return account;
        });

        var response = service.create(new AdminCreateUserRequest(
                "user@example.com",
                "QueueCare123!",
                "User",
                null,
                AccountRole.ROLE_USER,
                AccountStatus.ACTIVE,
                null,
                organizationId,
                null
        ));

        assertThat(response.roles()).doesNotContain(AccountRole.ROLE_ADMIN);
    }

    @Test
    void lastActiveSystemAdminCannotBeDemoted() {
        Account actor = systemAdmin();
        Account target = systemAdmin();
        UUID targetId = UUID.randomUUID();
        when(authorizationService.currentAccount()).thenReturn(actor);
        when(accountRepository.findById(targetId)).thenReturn(java.util.Optional.of(target));
        when(accountRepository.findAll()).thenReturn(List.of(target));

        assertThatThrownBy(() -> service.updateRoles(targetId, new RolesRequest(
                Set.of(AccountRole.ROLE_USER),
                null,
                null,
                null
        ))).isInstanceOf(BusinessException.class)
                .hasMessage("Không thể hạ quyền quản trị viên hệ thống cuối cùng");
    }

    @Test
    void lastActiveSystemAdminCannotBeDeactivated() {
        Account actor = systemAdmin();
        Account target = systemAdmin();
        UUID targetId = UUID.randomUUID();
        setId(actor, UUID.randomUUID());
        setId(target, targetId);
        when(authorizationService.currentAccount()).thenReturn(actor);
        when(accountRepository.findById(targetId)).thenReturn(java.util.Optional.of(target));
        when(accountRepository.findAll()).thenReturn(List.of(target));

        assertThatThrownBy(() -> service.updateStatus(
                targetId,
                new StatusRequest(AccountStatus.INACTIVE)
        )).isInstanceOf(BusinessException.class)
                .hasMessage("Không thể vô hiệu hóa quản trị viên hệ thống cuối cùng");
    }

    private Account organizationAdmin(UUID organizationId) {
        Account account = new Account("org-admin@example.com", "hash", "Org Admin", null);
        account.setRoles(Set.of(AccountRole.ROLE_ADMIN));
        account.assignAdminScope(AdminScope.ORGANIZATION, organizationId, null);
        return account;
    }

    private Account systemAdmin() {
        Account account = new Account("system-admin@example.com", "hash", "System Admin", null);
        account.changeStatus(AccountStatus.ACTIVE);
        account.setRoles(Set.of(AccountRole.ROLE_ADMIN));
        account.assignAdminScope(AdminScope.SYSTEM, null, null);
        return account;
    }

    private void setId(Account account, UUID id) {
        try {
            var field = account.getClass().getSuperclass().getDeclaredField("id");
            field.setAccessible(true);
            field.set(account, id);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }
}

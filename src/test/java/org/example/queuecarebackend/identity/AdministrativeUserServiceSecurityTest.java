package org.example.queuecarebackend.identity;

import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.facility.entity.Facility;
import org.example.queuecarebackend.facility.repository.FacilityRepository;
import org.example.queuecarebackend.identity.dto.AdminCreateUserRequest;
import org.example.queuecarebackend.identity.dto.AdminUpdateUserRequest;
import org.example.queuecarebackend.identity.dto.ResetPasswordRequest;
import org.example.queuecarebackend.identity.dto.RolesRequest;
import org.example.queuecarebackend.identity.dto.StatusRequest;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.entity.AccountStatus;
import org.example.queuecarebackend.identity.entity.AdminScope;
import org.example.queuecarebackend.identity.repository.AccountRepository;
import org.example.queuecarebackend.identity.repository.RefreshTokenRepository;
import org.example.queuecarebackend.identity.security.AccountPrincipal;
import org.example.queuecarebackend.identity.security.SessionRevocationService;
import org.example.queuecarebackend.identity.service.AdministrativeUserService;
import org.example.queuecarebackend.identity.service.AuditService;
import org.example.queuecarebackend.identity.service.AuthorizationService;
import org.example.queuecarebackend.organization.entity.Organization;
import org.example.queuecarebackend.organization.repository.OrganizationRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdministrativeUserServiceSecurityTest {
    private final AccountRepository accountRepository = mock(AccountRepository.class);
    private final OrganizationRepository organizationRepository = mock(OrganizationRepository.class);
    private final FacilityRepository facilityRepository = mock(FacilityRepository.class);
    private final RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final AuthorizationService authorizationService = mock(AuthorizationService.class);
    private final AuditService auditService = mock(AuditService.class);
    private final SessionRevocationService sessionRevocationService = mock(SessionRevocationService.class);
    private final AdministrativeUserService service = new AdministrativeUserService(
            accountRepository, organizationRepository, facilityRepository, refreshTokenRepository, passwordEncoder,
            authorizationService, auditService, sessionRevocationService
    );

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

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
        when(accountRepository.findActiveSystemAdminsForUpdate(
                AccountStatus.ACTIVE, AdminScope.SYSTEM, AccountRole.ROLE_ADMIN
        )).thenReturn(List.of(target));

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
        when(accountRepository.findActiveSystemAdminsForUpdate(
                AccountStatus.ACTIVE, AdminScope.SYSTEM, AccountRole.ROLE_ADMIN
        )).thenReturn(List.of(target));

        assertThatThrownBy(() -> service.updateStatus(
                targetId,
                new StatusRequest(AccountStatus.INACTIVE)
        )).isInstanceOf(BusinessException.class)
                .hasMessage("Không thể vô hiệu hóa quản trị viên hệ thống cuối cùng");
    }

    @Test
    void malformedAdminScopeTuplesAreRejectedWhenCreatingAdmins() {
        when(authorizationService.currentAccount()).thenReturn(systemAdmin());

        assertCreateRejected(AdminScope.SYSTEM, UUID.randomUUID(), null);
        assertCreateRejected(AdminScope.SYSTEM, null, UUID.randomUUID());
        assertCreateRejected(AdminScope.ORGANIZATION, null, null);
        assertCreateRejected(AdminScope.ORGANIZATION, UUID.randomUUID(), UUID.randomUUID());
        assertCreateRejected(AdminScope.FACILITY, UUID.randomUUID(), null);
        assertCreateRejected(AdminScope.FACILITY, null, UUID.randomUUID());

        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    void facilityAdminScopeMustMatchTheFacilitiesParentOrganization() {
        UUID requestedOrganizationId = UUID.randomUUID();
        UUID parentOrganizationId = UUID.randomUUID();
        UUID facilityId = UUID.randomUUID();
        Organization parent = mock(Organization.class);
        Facility facility = mock(Facility.class);
        when(parent.getId()).thenReturn(parentOrganizationId);
        when(facility.getOrganization()).thenReturn(parent);
        when(facilityRepository.findById(facilityId)).thenReturn(java.util.Optional.of(facility));
        when(authorizationService.currentAccount()).thenReturn(systemAdmin());

        assertThatThrownBy(() -> service.create(adminRequest(
                AdminScope.FACILITY, requestedOrganizationId, facilityId
        ))).isInstanceOf(BusinessException.class);

        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    void unknownOrganizationAndFacilityScopeIdsAreRejected() {
        UUID organizationId = UUID.randomUUID();
        UUID facilityId = UUID.randomUUID();
        when(authorizationService.currentAccount()).thenReturn(systemAdmin());
        when(organizationRepository.existsById(organizationId)).thenReturn(false);
        when(facilityRepository.findById(facilityId)).thenReturn(java.util.Optional.empty());

        assertCreateRejected(AdminScope.ORGANIZATION, organizationId, null);
        assertCreateRejected(AdminScope.FACILITY, organizationId, facilityId);

        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    void malformedAdminScopeTupleIsRejectedWhenUpdatingRoles() {
        UUID targetId = UUID.randomUUID();
        Account target = userAccount();
        setId(target, targetId);
        when(authorizationService.currentAccount()).thenReturn(systemAdmin());
        when(accountRepository.findById(targetId)).thenReturn(java.util.Optional.of(target));

        assertThatThrownBy(() -> service.updateRoles(targetId, new RolesRequest(
                Set.of(AccountRole.ROLE_ADMIN),
                AdminScope.SYSTEM,
                UUID.randomUUID(),
                null
        ))).isInstanceOf(BusinessException.class);

        assertThat(target.getRoles()).containsExactly(AccountRole.ROLE_USER);
        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    void systemAdminCanCreateAdminsWithCanonicalScopes() {
        UUID organizationId = UUID.randomUUID();
        UUID facilityId = UUID.randomUUID();
        Organization parent = mock(Organization.class);
        Facility facility = mock(Facility.class);
        when(parent.getId()).thenReturn(organizationId);
        when(facility.getOrganization()).thenReturn(parent);
        when(organizationRepository.existsById(organizationId)).thenReturn(true);
        when(facilityRepository.findById(facilityId)).thenReturn(java.util.Optional.of(facility));
        when(authorizationService.currentAccount()).thenReturn(systemAdmin());
        when(passwordEncoder.encode(any(CharSequence.class))).thenReturn("test-only-hash");
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> {
            Account account = invocation.getArgument(0);
            setId(account, UUID.randomUUID());
            return account;
        });

        var system = service.create(adminRequest(AdminScope.SYSTEM, null, null));
        var organization = service.create(adminRequest(AdminScope.ORGANIZATION, organizationId, null));
        var facilityAdmin = service.create(adminRequest(AdminScope.FACILITY, organizationId, facilityId));

        assertThat(system.adminScope()).isEqualTo(AdminScope.SYSTEM);
        assertThat(system.organizationId()).isNull();
        assertThat(system.facilityId()).isNull();
        assertThat(organization.adminScope()).isEqualTo(AdminScope.ORGANIZATION);
        assertThat(organization.organizationId()).isEqualTo(organizationId);
        assertThat(organization.facilityId()).isNull();
        assertThat(facilityAdmin.adminScope()).isEqualTo(AdminScope.FACILITY);
        assertThat(facilityAdmin.organizationId()).isEqualTo(organizationId);
        assertThat(facilityAdmin.facilityId()).isEqualTo(facilityId);
    }

    @Test
    void systemAdminCanAssignCanonicalScopeDuringRoleUpdate() {
        UUID targetId = UUID.randomUUID();
        Account target = userAccount();
        setId(target, targetId);
        when(authorizationService.currentAccount()).thenReturn(systemAdmin());
        when(accountRepository.findById(targetId)).thenReturn(java.util.Optional.of(target));

        var response = service.updateRoles(targetId, new RolesRequest(
                Set.of(AccountRole.ROLE_ADMIN),
                AdminScope.SYSTEM,
                null,
                null
        ));

        assertThat(response.roles()).contains(AccountRole.ROLE_ADMIN);
        assertThat(response.adminScope()).isEqualTo(AdminScope.SYSTEM);
        assertThat(response.organizationId()).isNull();
        assertThat(response.facilityId()).isNull();
    }

    @Test
    void organizationAdminCannotReadOrResetSystemAdminEvenWithMatchingLegacyScopeIds() {
        UUID organizationId = UUID.randomUUID();
        assertScopedAdminCannotReadOrResetSystemAdmin(
                organizationAdmin(organizationId),
                organizationId,
                null
        );
    }

    @Test
    void facilityAdminCannotReadOrResetSystemAdminEvenWithMatchingLegacyScopeIds() {
        UUID organizationId = UUID.randomUUID();
        UUID facilityId = UUID.randomUUID();
        assertScopedAdminCannotReadOrResetSystemAdmin(
                facilityAdmin(organizationId, facilityId),
                organizationId,
                facilityId
        );
    }

    @Test
    void userCannotPromoteItselfThroughRoleUpdate() {
        authenticate(userAccount());
        AdministrativeUserService serviceWithRealAuthorization = newService(new AuthorizationService());

        assertThatThrownBy(() -> serviceWithRealAuthorization.updateRoles(
                UUID.randomUUID(),
                new RolesRequest(Set.of(AccountRole.ROLE_ADMIN), AdminScope.SYSTEM, null, null)
        )).isInstanceOf(BusinessException.class);
    }

    @Test
    void scopedAdminsCannotChangeRolesOrScope() {
        AdministrativeUserService serviceWithRealAuthorization = newService(new AuthorizationService());
        for (Account actor : List.of(
                organizationAdmin(UUID.randomUUID()),
                facilityAdmin(UUID.randomUUID(), UUID.randomUUID())
        )) {
            authenticate(actor);
            assertThatThrownBy(() -> serviceWithRealAuthorization.updateRoles(
                    UUID.randomUUID(),
                    new RolesRequest(Set.of(AccountRole.ROLE_ADMIN), AdminScope.SYSTEM, null, null)
            )).isInstanceOf(BusinessException.class);
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void systemAdminCanReadAndResetInScopeAccount() {
        UUID targetId = UUID.randomUUID();
        Account target = userAccount();
        setId(target, targetId);
        when(authorizationService.currentAccount()).thenReturn(systemAdmin());
        when(accountRepository.findById(targetId)).thenReturn(java.util.Optional.of(target));
        when(passwordEncoder.encode(any(CharSequence.class))).thenReturn("test-only-hash");

        assertThat(service.findById(targetId).id()).isEqualTo(targetId);
        assertThat(service.resetPassword(
                targetId,
                new ResetPasswordRequest("new-test-password")
        ).id()).isEqualTo(targetId);
    }

    @Test
    void accountRejectsStructurallyInvalidAdminScopeAssignments() {
        Account account = userAccount();

        assertThatThrownBy(() -> account.assignAdminScope(
                AdminScope.SYSTEM, UUID.randomUUID(), null
        )).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> account.assignAdminScope(
                AdminScope.ORGANIZATION, UUID.randomUUID(), UUID.randomUUID()
        )).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> account.assignAdminScope(
                AdminScope.FACILITY, null, UUID.randomUUID()
        )).isInstanceOf(IllegalArgumentException.class);
    }

    private void assertCreateRejected(AdminScope scope, UUID organizationId, UUID facilityId) {
        assertThatThrownBy(() -> service.create(adminRequest(scope, organizationId, facilityId)))
                .isInstanceOf(BusinessException.class);
    }

    private void assertScopedAdminCannotReadOrResetSystemAdmin(
            Account actor,
            UUID organizationId,
            UUID facilityId
    ) {
        UUID targetId = UUID.randomUUID();
        Account target = systemAdmin();
        setId(target, targetId);
        target.setManagementScope(organizationId, facilityId);
        when(authorizationService.currentAccount()).thenReturn(actor);
        when(accountRepository.findById(targetId)).thenReturn(java.util.Optional.of(target));

        assertThatThrownBy(() -> service.findById(targetId)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.update(
                targetId,
                new AdminUpdateUserRequest("Blocked Update", null)
        )).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.updateStatus(
                targetId,
                new StatusRequest(AccountStatus.INACTIVE)
        )).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.resetPassword(
                targetId,
                new ResetPasswordRequest("new-test-password")
        )).isInstanceOf(BusinessException.class);
        verify(passwordEncoder, never()).encode(any(CharSequence.class));
    }

    private AdminCreateUserRequest adminRequest(AdminScope scope, UUID organizationId, UUID facilityId) {
        return new AdminCreateUserRequest(
                "test-" + UUID.randomUUID() + "@example.test",
                "test-only-password",
                "Test Admin",
                null,
                AccountRole.ROLE_ADMIN,
                AccountStatus.ACTIVE,
                scope,
                organizationId,
                facilityId
        );
    }

    private AdministrativeUserService newService(AuthorizationService authService) {
        return new AdministrativeUserService(
                accountRepository, organizationRepository, facilityRepository, refreshTokenRepository,
                passwordEncoder, authService, auditService, sessionRevocationService
        );
    }

    private void authenticate(Account account) {
        AccountPrincipal principal = new AccountPrincipal(account);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities())
        );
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

    private Account facilityAdmin(UUID organizationId, UUID facilityId) {
        Account account = new Account("facility-admin@example.test", "not-a-real-hash", "Facility Admin", null);
        account.setRoles(Set.of(AccountRole.ROLE_ADMIN));
        account.assignAdminScope(AdminScope.FACILITY, organizationId, facilityId);
        return account;
    }

    private Account userAccount() {
        Account account = new Account("user@example.test", "not-a-real-hash", "Test User", null);
        account.setRoles(Set.of(AccountRole.ROLE_USER));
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

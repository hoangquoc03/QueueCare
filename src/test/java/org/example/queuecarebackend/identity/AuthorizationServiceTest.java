package org.example.queuecarebackend.identity;

import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.entity.AdminScope;
import org.example.queuecarebackend.identity.security.AccountPrincipal;
import org.example.queuecarebackend.identity.service.AuthorizationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuthorizationServiceTest {
    private final AuthorizationService authorizationService = new AuthorizationService();

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void organizationAdminCanOnlyManageAssignedOrganization() {
        UUID allowed = UUID.randomUUID();
        UUID denied = UUID.randomUUID();
        authenticateAdmin(AdminScope.ORGANIZATION, allowed, null);

        assertThatCode(() -> authorizationService.ensureOrganizationScope(allowed))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> authorizationService.ensureOrganizationScope(denied))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void facilityAdminCanOnlyManageAssignedFacility() {
        UUID organizationId = UUID.randomUUID();
        UUID allowed = UUID.randomUUID();
        UUID denied = UUID.randomUUID();
        authenticateAdmin(AdminScope.FACILITY, organizationId, allowed);

        assertThatCode(() -> authorizationService.ensureFacilityScope(organizationId, allowed))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> authorizationService.ensureFacilityScope(organizationId, denied))
                .isInstanceOf(BusinessException.class);
    }

    private void authenticateAdmin(AdminScope scope, UUID organizationId, UUID facilityId) {
        Account account = new Account("admin@example.com", "hash", "Admin", null);
        account.setRoles(java.util.Set.of(AccountRole.ROLE_ADMIN));
        account.assignAdminScope(scope, organizationId, facilityId);
        AccountPrincipal principal = new AccountPrincipal(account);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }
}

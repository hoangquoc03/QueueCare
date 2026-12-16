package org.example.queuecarebackend.identity.service;

import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.entity.AccountStatus;
import org.example.queuecarebackend.identity.entity.AdminScope;
import org.example.queuecarebackend.identity.security.AccountPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class AuthorizationService {
    public Account currentAccount() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AccountPrincipal principal)) {
            throw new BusinessException("Yêu cầu xác thực", HttpStatus.UNAUTHORIZED);
        }
        return principal.account();
    }

    public void requireAdmin() {
        Account account = currentAccount();
        if (!account.getRoles().contains(AccountRole.ROLE_ADMIN)
                || account.getStatus() != AccountStatus.ACTIVE) {
            throw new BusinessException("Không có quyền truy cập", HttpStatus.FORBIDDEN);
        }
    }

    public void requireSystemAdmin() {
        requireAdmin();
        Account account = currentAccount();
        if (account.getAdminScope() != AdminScope.SYSTEM) {
            throw new BusinessException("Chỉ quản trị viên hệ thống mới có quyền thực hiện thao tác này",
                    HttpStatus.FORBIDDEN);
        }
    }

    public void ensureOrganizationScope(UUID organizationId) {
        requireAdmin();
        Account account = currentAccount();
        if (account.getAdminScope() == AdminScope.SYSTEM) {
            return;
        }
        if (account.getAdminScope() == AdminScope.ORGANIZATION
                && organizationId.equals(account.getOrganizationId())) {
            return;
        }
        if (account.getAdminScope() == AdminScope.FACILITY) {
            throw new BusinessException("Quản trị viên cơ sở không thể quản lý tổ chức trực tiếp",
                    HttpStatus.FORBIDDEN);
        }
        throw new BusinessException("Tổ chức nằm ngoài phạm vi quản lý", HttpStatus.FORBIDDEN);
    }

    public void ensureFacilityScope(UUID organizationId, UUID facilityId) {
        requireAdmin();
        Account account = currentAccount();
        if (account.getAdminScope() == AdminScope.SYSTEM) {
            return;
        }
        if (account.getAdminScope() == AdminScope.ORGANIZATION
                && organizationId != null
                && organizationId.equals(account.getOrganizationId())) {
            return;
        }
        if (account.getAdminScope() == AdminScope.FACILITY
                && facilityId != null
                && facilityId.equals(account.getFacilityId())) {
            return;
        }
        throw new BusinessException("Cơ sở nằm ngoài phạm vi quản lý", HttpStatus.FORBIDDEN);
    }

    public boolean canManageOrganization(Account account, UUID organizationId) {
        if (account.getAdminScope() == AdminScope.SYSTEM) return true;
        return account.getAdminScope() == AdminScope.ORGANIZATION
                && organizationId.equals(account.getOrganizationId());
    }

    public boolean canManageFacility(Account account, UUID organizationId, UUID facilityId) {
        if (account.getAdminScope() == AdminScope.SYSTEM) return true;
        if (account.getAdminScope() == AdminScope.ORGANIZATION) {
            return organizationId.equals(account.getOrganizationId());
        }
        return account.getAdminScope() == AdminScope.FACILITY
                && facilityId.equals(account.getFacilityId());
    }
}

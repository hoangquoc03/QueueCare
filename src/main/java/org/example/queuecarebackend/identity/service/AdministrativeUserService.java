package org.example.queuecarebackend.identity.service;

import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.common.exception.DuplicateResourceException;
import org.example.queuecarebackend.common.exception.ResourceNotFoundException;
import org.example.queuecarebackend.common.response.PageResponse;
import org.example.queuecarebackend.facility.entity.Facility;
import org.example.queuecarebackend.facility.repository.FacilityRepository;
import org.example.queuecarebackend.identity.dto.AccountResponse;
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
import org.example.queuecarebackend.identity.query.AdministrativeUserQuerySupport;
import org.example.queuecarebackend.identity.security.SessionRevocationService;
import org.example.queuecarebackend.organization.repository.OrganizationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AdministrativeUserService {
    private final AccountRepository accountRepository;
    private final OrganizationRepository organizationRepository;
    private final FacilityRepository facilityRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final SessionRevocationService sessionRevocationService;

    public AdministrativeUserService(
            AccountRepository accountRepository,
            OrganizationRepository organizationRepository,
            FacilityRepository facilityRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            AuthorizationService authorizationService,
            AuditService auditService,
            SessionRevocationService sessionRevocationService
    ) {
        this.accountRepository = accountRepository;
        this.organizationRepository = organizationRepository;
        this.facilityRepository = facilityRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.sessionRevocationService = sessionRevocationService;
    }

    @Transactional(readOnly = true)
    public PageResponse<AccountResponse> findAll(Pageable pageable) {
        Account actor = authorizationService.currentAccount();
        authorizationService.requireAdmin();
        Pageable validatedPageable = AdministrativeUserQuerySupport.validate(pageable);
        Page<UUID> accountIds;
        if (actor.getAdminScope() == AdminScope.SYSTEM) {
            accountIds = accountRepository.findAccountIds(validatedPageable);
        } else if (actor.getAdminScope() == AdminScope.ORGANIZATION
                && actor.getOrganizationId() != null) {
            accountIds = accountRepository.findAccountIdsByOrganizationScope(
                    actor.getOrganizationId(), AdminScope.SYSTEM, AccountRole.ROLE_ADMIN, validatedPageable
            );
        } else if (actor.getAdminScope() == AdminScope.FACILITY
                && actor.getFacilityId() != null) {
            accountIds = accountRepository.findAccountIdsByFacilityScope(
                    actor.getFacilityId(), AdminScope.SYSTEM, AccountRole.ROLE_ADMIN, validatedPageable
            );
        } else {
            accountIds = Page.empty(validatedPageable);
        }

        return PageResponse.from(loadAccountsInPageOrder(accountIds), this::toResponse);
    }

    private Page<Account> loadAccountsInPageOrder(Page<UUID> accountIds) {
        if (accountIds.isEmpty()) {
            return new PageImpl<>(List.of(), accountIds.getPageable(), accountIds.getTotalElements());
        }

        Map<UUID, Account> accountsById = accountRepository
                .findAllWithRolesByIdIn(accountIds.getContent())
                .stream()
                .collect(Collectors.toMap(Account::getId, Function.identity()));
        List<Account> orderedAccounts = accountIds.getContent().stream()
                .map(id -> {
                    Account account = accountsById.get(id);
                    if (account == null) {
                        throw new IllegalStateException("Account page changed while it was being loaded");
                    }
                    return account;
                })
                .toList();
        return new PageImpl<>(orderedAccounts, accountIds.getPageable(), accountIds.getTotalElements());
    }

    @Transactional(readOnly = true)
    public AccountResponse findById(UUID id) {
        Account actor = authorizationService.currentAccount();
        authorizationService.requireAdmin();
        Account account = getAccount(id);
        if (!isInScope(actor, account)) {
            throw new BusinessException("Người dùng nằm ngoài phạm vi quản lý", HttpStatus.FORBIDDEN);
        }
        return toResponse(account);
    }

    @Transactional
    public AccountResponse create(AdminCreateUserRequest request) {
        Account actor = authorizationService.currentAccount();
        authorizationService.requireAdmin();
        AccountRole role = request.role() == null ? AccountRole.ROLE_USER : request.role();
        if (role == AccountRole.ROLE_DOCTOR) {
            throw new BusinessException(
                    "ROLE_DOCTOR chỉ được cấp khi liên kết hồ sơ bác sĩ",
                    HttpStatus.FORBIDDEN
            );
        }
        if (role == AccountRole.ROLE_ADMIN) {
            authorizationService.requireSystemAdmin();
            validateAdminScope(request.adminScope(), request.organizationId(), request.facilityId());
        } else {
            enforceUserCreationScope(actor, request.organizationId(), request.facilityId());
        }
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (accountRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("Email đã được sử dụng");
        }
        Account account = new Account(email, passwordEncoder.encode(request.password()),
                request.fullName().trim(), normalizeOptional(request.phone()));
        account.changeStatus(request.status() == null ? AccountStatus.ACTIVE : request.status());
        account.setRoles(Set.of(role));
        if (role == AccountRole.ROLE_ADMIN) {
            account.assignAdminScope(request.adminScope(), request.organizationId(), request.facilityId());
        } else if (actor.getAdminScope() == AdminScope.ORGANIZATION) {
            account.setManagementScope(request.organizationId(), null);
        } else if (actor.getAdminScope() == AdminScope.FACILITY) {
            account.setManagementScope(actor.getOrganizationId(), actor.getFacilityId());
        }
        account = accountRepository.save(account);
        audit(actor, "ACCOUNT_CREATE", account, "SUCCESS");
        return toResponse(account);
    }

    @Transactional
    public AccountResponse update(UUID id, AdminUpdateUserRequest request) {
        Account actor = authorizationService.currentAccount();
        authorizationService.requireAdmin();
        Account account = getScopedAccount(actor, id);
        account.updateProfile(request.fullName().trim(), normalizeOptional(request.phone()));
        audit(actor, "ACCOUNT_UPDATE", account, "SUCCESS");
        return toResponse(account);
    }

    @Transactional
    public AccountResponse updateStatus(UUID id, StatusRequest request) {
        Account actor = authorizationService.currentAccount();
        authorizationService.requireAdmin();
        Account account = getScopedAccount(actor, id);
        if (account.getId().equals(actor.getId())) {
            throw new BusinessException("Không thể tự thay đổi trạng thái tài khoản", HttpStatus.FORBIDDEN);
        }
        if (isLastActiveSystemAdmin(account, request.status())) {
            throw new BusinessException("Không thể vô hiệu hóa quản trị viên hệ thống cuối cùng",
                    HttpStatus.CONFLICT);
        }
        account.changeStatus(request.status());
        refreshTokenRepository.revokeAllForAccount(account);
        if (account.getId() != null) {
            sessionRevocationService.revokeAccountSessions(account.getId());
        }
        audit(actor, "ACCOUNT_STATUS_CHANGE", account, "SUCCESS");
        return toResponse(account);
    }

    @Transactional
    public AccountResponse updateRoles(UUID id, RolesRequest request) {
        Account actor = authorizationService.currentAccount();
        authorizationService.requireSystemAdmin();
        if (request.roles().contains(AccountRole.ROLE_DOCTOR)) {
            throw new BusinessException(
                    "ROLE_DOCTOR chỉ được cấp khi liên kết hồ sơ bác sĩ",
                    HttpStatus.FORBIDDEN
            );
        }
        Account account = getAccount(id);
        if (account.getRoles().contains(AccountRole.ROLE_DOCTOR)) {
            throw new BusinessException(
                    "Vai trò Doctor chỉ được quản lý qua hồ sơ bác sĩ",
                    HttpStatus.FORBIDDEN
            );
        }
        boolean removesAdmin = !request.roles().contains(AccountRole.ROLE_ADMIN);
        boolean movesAwayFromSystem = request.roles().contains(AccountRole.ROLE_ADMIN)
                && request.adminScope() != AdminScope.SYSTEM;
        if ((removesAdmin || movesAwayFromSystem)
                && isLastActiveSystemAdminAfterRoleChange(account)) {
            throw new BusinessException("Không thể hạ quyền quản trị viên hệ thống cuối cùng",
                    HttpStatus.CONFLICT);
        }
        if (request.roles().contains(AccountRole.ROLE_ADMIN)) {
            validateAdminScope(request.adminScope(), request.organizationId(), request.facilityId());
            account.assignAdminScope(request.adminScope(), request.organizationId(), request.facilityId());
        } else {
            account.setRoles(request.roles());
            account.revokeAdmin();
        }
        account.setRoles(request.roles());
        if (account.getId() != null) {
            sessionRevocationService.revokeAccountSessions(account.getId());
        }
        audit(actor, "ROLE_CHANGE", account, "SUCCESS");
        return toResponse(account);
    }

    @Transactional
    public AccountResponse resetPassword(UUID id, ResetPasswordRequest request) {
        Account actor = authorizationService.currentAccount();
        authorizationService.requireAdmin();
        Account account = getScopedAccount(actor, id);
        account.changePassword(passwordEncoder.encode(request.newPassword()));
        refreshTokenRepository.revokeAllForAccount(account);
        if (account.getId() != null) {
            sessionRevocationService.revokeAccountSessions(account.getId());
        }
        audit(actor, "PASSWORD_RESET", account, "SUCCESS");
        return toResponse(account);
    }

    private boolean isInScope(Account actor, Account target) {
        if (actor.getAdminScope() == AdminScope.SYSTEM) return true;
        if (target.getRoles().contains(AccountRole.ROLE_ADMIN)
                && target.getAdminScope() == AdminScope.SYSTEM) {
            return false;
        }
        if (actor.getAdminScope() == AdminScope.ORGANIZATION) {
            return actor.getOrganizationId() != null
                    && actor.getOrganizationId().equals(target.getOrganizationId());
        }
        if (actor.getAdminScope() == AdminScope.FACILITY) {
            return actor.getFacilityId() != null
                    && actor.getFacilityId().equals(target.getFacilityId());
        }
        return false;
    }

    private Account getScopedAccount(Account actor, UUID id) {
        Account account = getAccount(id);
        if (!isInScope(actor, account)) {
            throw new BusinessException("Người dùng nằm ngoài phạm vi quản lý", HttpStatus.FORBIDDEN);
        }
        return account;
    }

    private Account getAccount(UUID id) {
        return accountRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản"));
    }

    private void enforceUserCreationScope(Account actor, UUID organizationId, UUID facilityId) {
        if (actor.getAdminScope() == AdminScope.ORGANIZATION
                && (actor.getOrganizationId() == null || !actor.getOrganizationId().equals(organizationId))) {
            throw new BusinessException("Người dùng nằm ngoài phạm vi tổ chức", HttpStatus.FORBIDDEN);
        }
        if (actor.getAdminScope() == AdminScope.FACILITY
                && (actor.getFacilityId() == null || facilityId == null
                || !actor.getFacilityId().equals(facilityId))) {
            throw new BusinessException("Người dùng nằm ngoài phạm vi cơ sở", HttpStatus.FORBIDDEN);
        }
    }

    private void validateAdminScope(AdminScope scope, UUID organizationId, UUID facilityId) {
        if (scope == null) {
            throw new BusinessException("Phải chỉ định phạm vi quản trị", HttpStatus.BAD_REQUEST);
        }
        if (scope == AdminScope.SYSTEM) {
            if (organizationId != null || facilityId != null) {
                throw new BusinessException("Quản trị viên hệ thống không được gán tổ chức hoặc cơ sở",
                        HttpStatus.BAD_REQUEST);
            }
            return;
        }
        if (scope == AdminScope.ORGANIZATION) {
            if (organizationId == null) {
                throw new BusinessException("Thiếu tổ chức quản lý", HttpStatus.BAD_REQUEST);
            }
            if (facilityId != null) {
                throw new BusinessException("Quản trị viên tổ chức không được gán cơ sở",
                        HttpStatus.BAD_REQUEST);
            }
            if (!organizationRepository.existsById(organizationId)) {
                throw new BusinessException("Tổ chức quản lý không tồn tại", HttpStatus.BAD_REQUEST);
            }
            return;
        }
        if (organizationId == null || facilityId == null) {
            throw new BusinessException("Quản trị viên cơ sở phải có tổ chức và cơ sở quản lý",
                    HttpStatus.BAD_REQUEST);
        }
        Facility facility = facilityRepository.findById(facilityId)
                .orElseThrow(() -> new BusinessException("Cơ sở quản lý không tồn tại", HttpStatus.BAD_REQUEST));
        if (facility.getOrganization() == null
                || !organizationId.equals(facility.getOrganization().getId())) {
            throw new BusinessException("Tổ chức quản lý không khớp với cơ sở", HttpStatus.BAD_REQUEST);
        }
    }

    private boolean isLastActiveSystemAdmin(Account account, AccountStatus newStatus) {
        if (!account.getRoles().contains(AccountRole.ROLE_ADMIN)
                || account.getAdminScope() != AdminScope.SYSTEM
                || newStatus == AccountStatus.ACTIVE) {
            return false;
        }
        return accountRepository.findActiveSystemAdminsForUpdate(
                AccountStatus.ACTIVE, AdminScope.SYSTEM, AccountRole.ROLE_ADMIN
        ).size() <= 1;
    }

    private boolean isLastActiveSystemAdminAfterRoleChange(Account account) {
        if (account.getStatus() != AccountStatus.ACTIVE
                || !account.getRoles().contains(AccountRole.ROLE_ADMIN)
                || account.getAdminScope() != AdminScope.SYSTEM) {
            return false;
        }
        return accountRepository.findActiveSystemAdminsForUpdate(
                AccountStatus.ACTIVE, AdminScope.SYSTEM, AccountRole.ROLE_ADMIN
        ).size() <= 1;
    }

    private void audit(Account actor, String action, Account target, String result) {
        auditService.record(actor.getId(), action, "ACCOUNT", target.getId().toString(), result,
                target.getOrganizationId(), target.getFacilityId());
    }

    private AccountResponse toResponse(Account account) {
        return new AccountResponse(
                account.getId(), account.getEmail(), account.getFullName(), account.getPhone(),
                account.getStatus(), Set.copyOf(account.getRoles()), account.getAdminScope(),
                account.getOrganizationId(), account.getFacilityId(),
                account.getCreatedAt(), account.getUpdatedAt()
        );
    }

    private String normalizeOptional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}

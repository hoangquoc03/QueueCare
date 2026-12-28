package org.example.queuecarebackend.identity.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.DynamicUpdate;
import org.example.queuecarebackend.common.persistence.AuditableEntity;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

@Entity
@DynamicUpdate
@Table(name = "accounts", uniqueConstraints = @UniqueConstraint(name = "uk_accounts_email", columnNames = "email"))
public class Account extends AuditableEntity {
    @Column(nullable = false, length = 254)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(length = 30)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private AccountStatus status = AccountStatus.ACTIVE;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "account_roles", joinColumns = @JoinColumn(name = "account_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 32)
    private Set<AccountRole> roles = EnumSet.of(AccountRole.ROLE_USER);

    @Enumerated(EnumType.STRING)
    @Column(name = "admin_scope", length = 32)
    private AdminScope adminScope;

    @Column(name = "organization_id")
    private UUID organizationId;

    @Column(name = "facility_id")
    private UUID facilityId;

    @Column(name = "session_version")
    private Long sessionVersion = 0L;

    protected Account() {
    }

    public Account(String email, String passwordHash, String fullName, String phone) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.phone = phone;
    }

    public void updateProfile(String fullName, String phone) {
        this.fullName = fullName;
        this.phone = phone;
    }

    public void changePassword(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public long getSessionVersion() {
        return sessionVersion == null ? 0L : sessionVersion;
    }

    public void changeStatus(AccountStatus status) {
        this.status = status;
    }

    public void setRoles(Set<AccountRole> roles) {
        this.roles.clear();
        this.roles.addAll(roles);
    }

    public void addRole(AccountRole role) {
        this.roles.add(role);
    }

    public void assignAdminScope(AdminScope scope, UUID organizationId, UUID facilityId) {
        if (scope == null
                || (scope == AdminScope.SYSTEM && (organizationId != null || facilityId != null))
                || (scope == AdminScope.ORGANIZATION && (organizationId == null || facilityId != null))
                || (scope == AdminScope.FACILITY && (organizationId == null || facilityId == null))) {
            throw new IllegalArgumentException("Invalid admin scope assignment");
        }
        this.adminScope = scope;
        this.organizationId = organizationId;
        this.facilityId = facilityId;
        this.roles.add(AccountRole.ROLE_ADMIN);
    }

    public void revokeAdmin() {
        this.roles.remove(AccountRole.ROLE_ADMIN);
        this.adminScope = null;
        this.organizationId = null;
        this.facilityId = null;
    }

    public void setManagementScope(UUID organizationId, UUID facilityId) {
        this.organizationId = organizationId;
        this.facilityId = facilityId;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public String getPhone() {
        return phone;
    }

    public AccountStatus getStatus() {
        return status;
    }

    public Set<AccountRole> getRoles() {
        return roles;
    }

    public AdminScope getAdminScope() {
        return adminScope;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public UUID getFacilityId() {
        return facilityId;
    }
}

package org.example.queuecarebackend.identity.dto;

import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.entity.AccountStatus;
import org.example.queuecarebackend.identity.entity.AdminScope;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record AccountResponse(
        UUID id,
        String email,
        String fullName,
        String phone,
        AccountStatus status,
        Set<AccountRole> roles,
        AdminScope adminScope,
        UUID organizationId,
        UUID facilityId,
        Instant createdAt,
        Instant updatedAt
) {
}

package org.example.queuecarebackend.identity.dto;

import jakarta.validation.constraints.NotEmpty;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.entity.AdminScope;

import java.util.Set;
import java.util.UUID;

public record RolesRequest(
        @NotEmpty Set<AccountRole> roles,
        AdminScope adminScope,
        UUID organizationId,
        UUID facilityId
) {
}

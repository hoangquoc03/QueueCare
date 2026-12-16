package org.example.queuecarebackend.identity.security;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
public class SessionRevocationService {
    private final ConcurrentMap<UUID, Instant> invalidBeforeByAccount = new ConcurrentHashMap<>();

    public void revokeAccountSessions(UUID accountId) {
        invalidBeforeByAccount.put(accountId, Instant.now());
    }

    public boolean isTokenCurrent(UUID accountId, Instant issuedAt) {
        if (issuedAt == null) {
            return false;
        }
        Instant invalidBefore = invalidBeforeByAccount.get(accountId);
        return invalidBefore == null || issuedAt.isAfter(invalidBefore)
                || issuedAt.equals(invalidBefore);
    }
}

package org.example.queuecarebackend.identity;

import org.example.queuecarebackend.identity.security.SessionRevocationService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SessionRevocationSecurityTest {
    @Test
    void tokenIssuedBeforeLogoutIsRejected() throws Exception {
        SessionRevocationService service = new SessionRevocationService();
        UUID accountId = UUID.randomUUID();
        Instant beforeLogout = Instant.now().minusSeconds(1);

        service.revokeAccountSessions(accountId);

        assertThat(service.isTokenCurrent(accountId, beforeLogout)).isFalse();
        assertThat(service.isTokenCurrent(UUID.randomUUID(), beforeLogout)).isTrue();
    }
}

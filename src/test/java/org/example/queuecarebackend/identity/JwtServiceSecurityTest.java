package org.example.queuecarebackend.identity;

import io.jsonwebtoken.JwtException;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.security.JwtService;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceSecurityTest {
    private final JwtService jwtService = new JwtService(
            "queuecare-test-secret-that-is-at-least-32-characters",
            15,
            "queuecare",
            "queuecare-api"
    );

    @Test
    void tokenHasValidSignatureIssuerAudienceAndAccountSubject() {
        Account account = account();
        String token = jwtService.generateAccessToken(account);

        assertThat(jwtService.parseAccountId(token)).isEqualTo(account.getId());
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = jwtService.generateAccessToken(account());
        String tampered = token.substring(0, token.length() - 1)
                + (token.endsWith("a") ? "b" : "a");

        assertThatThrownBy(() -> jwtService.parseAccountId(tampered))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService expiredService = new JwtService(
                "queuecare-test-secret-that-is-at-least-32-characters",
                0,
                "queuecare",
                "queuecare-api"
        );
        String token = expiredService.generateAccessToken(account());

        assertThatThrownBy(() -> expiredService.parseAccountId(token))
                .isInstanceOf(JwtException.class);
    }

    private Account account() {
        Account account = new Account("user@example.com", "hash", "User", null);
        account.setRoles(Set.of(AccountRole.ROLE_USER));
        setId(account, UUID.randomUUID());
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

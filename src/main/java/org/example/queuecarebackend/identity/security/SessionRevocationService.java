package org.example.queuecarebackend.identity.security;

import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.repository.AccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class SessionRevocationService {
    private final AccountRepository accountRepository;

    public SessionRevocationService(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Transactional
    public void revokeAccountSessions(UUID accountId) {
        if (accountRepository.incrementSessionVersion(accountId) != 1) {
            throw new IllegalStateException("Cannot revoke sessions for a missing account");
        }
    }

    public boolean isTokenCurrent(Account account, long tokenSessionVersion) {
        return tokenSessionVersion == account.getSessionVersion();
    }
}

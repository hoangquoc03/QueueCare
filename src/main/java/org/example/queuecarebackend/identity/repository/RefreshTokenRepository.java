package org.example.queuecarebackend.identity.repository;

import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Modifying
    @Query("update RefreshToken t set t.revoked = true where t.account = :account and t.revoked = false")
    void revokeAllForAccount(Account account);
}

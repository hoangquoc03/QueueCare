package org.example.queuecarebackend.identity.repository;

import jakarta.persistence.LockModeType;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.entity.AccountStatus;
import org.example.queuecarebackend.identity.entity.AdminScope;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.data.jpa.repository.Modifying;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccountRepository extends JpaRepository<Account, UUID> {
    Optional<Account> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select account from Account account join account.roles role
            where account.status = :status
              and account.adminScope = :scope
              and role = :adminRole
            order by account.id
            """)
    List<Account> findActiveSystemAdminsForUpdate(
            @Param("status") AccountStatus status,
            @Param("scope") AdminScope scope,
            @Param("adminRole") AccountRole adminRole
    );

    @Modifying
    @Query("""
            update Account account
            set account.sessionVersion = coalesce(account.sessionVersion, 0L) + 1L
            where account.id = :accountId
            """)
    int incrementSessionVersion(@Param("accountId") UUID accountId);
}

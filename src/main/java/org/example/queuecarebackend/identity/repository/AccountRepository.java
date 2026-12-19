package org.example.queuecarebackend.identity.repository;

import jakarta.persistence.LockModeType;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.entity.AccountStatus;
import org.example.queuecarebackend.identity.entity.AdminScope;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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

    @Query(
            value = "select account.id from Account account",
            countQuery = "select count(account.id) from Account account"
    )
    Page<UUID> findAccountIds(Pageable pageable);

    @Query(
            value = """
                    select account.id
                    from Account account
                    where account.organizationId = :organizationId
                      and not exists (
                          select target.id
                          from Account target join target.roles role
                          where target.id = account.id
                            and target.adminScope = :systemScope
                            and role = :adminRole
                      )
                    """,
            countQuery = """
                    select count(account.id)
                    from Account account
                    where account.organizationId = :organizationId
                      and not exists (
                          select target.id
                          from Account target join target.roles role
                          where target.id = account.id
                            and target.adminScope = :systemScope
                            and role = :adminRole
                      )
                    """
    )
    Page<UUID> findAccountIdsByOrganizationScope(
            @Param("organizationId") UUID organizationId,
            @Param("systemScope") AdminScope systemScope,
            @Param("adminRole") AccountRole adminRole,
            Pageable pageable
    );

    @Query(
            value = """
                    select account.id
                    from Account account
                    where account.facilityId = :facilityId
                      and not exists (
                          select target.id
                          from Account target join target.roles role
                          where target.id = account.id
                            and target.adminScope = :systemScope
                            and role = :adminRole
                      )
                    """,
            countQuery = """
                    select count(account.id)
                    from Account account
                    where account.facilityId = :facilityId
                      and not exists (
                          select target.id
                          from Account target join target.roles role
                          where target.id = account.id
                            and target.adminScope = :systemScope
                            and role = :adminRole
                      )
                    """
    )
    Page<UUID> findAccountIdsByFacilityScope(
            @Param("facilityId") UUID facilityId,
            @Param("systemScope") AdminScope systemScope,
            @Param("adminRole") AccountRole adminRole,
            Pageable pageable
    );

    @Query("""
            select distinct account
            from Account account
            left join fetch account.roles
            where account.id in :accountIds
            """)
    List<Account> findAllWithRolesByIdIn(@Param("accountIds") List<UUID> accountIds);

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

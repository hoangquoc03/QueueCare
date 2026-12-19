# QUEUECARE Security Hardening

> **Historical phase report:** Scope, test counts, and statements such as “No Hospital Discovery or Booking work was started” describe this hardening phase only. Discovery was implemented in later phases. The latest repository status and test result are summarized in [the project audit](QUEUECARE_PROJECT_AUDIT.md). PostgreSQL and runtime Swagger/OpenAPI remain unverified.

## Scope and safety

This phase addressed the four foundation findings in the project audit and implementation roadmap:

1. Failed-login audit records could roll back with the authentication transaction.
2. Access-session revocation existed only in process memory.
3. Concurrent account changes could deactivate or demote the last active SYSTEM ADMIN.
4. PATCH responses could map `updatedAt` before Hibernate ran `@PreUpdate`.

All persistence integration tests used isolated H2 databases. No PostgreSQL connection, real account, production secret, or business data was used or changed. No backend instance was started or restarted. Postman collections were unchanged because no API contract changed.

## Root causes and fixes

### A. Failed login audit

**Root cause:** `AuthenticationService.login()` wrote the failure event through the normal `AuditService.record()` transaction and then threw a runtime `BusinessException`. The transaction rollback also discarded that event.

**Fix:** Added `AuditService.recordLoginFailure()` with `REQUIRES_NEW`, and routed bad credentials, inactive/locked accounts, and pending-verification failures through it. The event stores only the existing account identifier/email and status metadata; it never stores a password, JWT, or refresh token.

**Regression evidence:** `FailedLoginAuditIntegrationTest.failedLoginAuditSurvivesAuthenticationTransactionRollback()` verifies the failure event remains queryable after `login()` throws.

### B. Session revocation

**Root cause:** `SessionRevocationService` stored invalidation timestamps in a `ConcurrentHashMap`, which disappears at restart and is not shared between instances.

**Fix:** Added nullable `accounts.session_version` mapping, included `sessionVersion` in newly issued access JWTs, and changed revocation to atomically increment the persisted value. The authentication filter compares the signed claim with the account value it already loads from persistence. A legacy token with no version claim is treated as version `0`; it remains compatible until that account is revoked, after which it is rejected. `@DynamicUpdate` prevents unrelated entity updates in the same persistence context from overwriting the atomic version increment with a stale value.

This remains a global per-account revocation policy: incrementing the version invalidates all access tokens issued with the previous version.

**Regression evidence:** `SessionRevocationSecurityTest.revocationPersistsAndRejectsExistingAccessToken()` checks that the old access token is accepted before revocation, rejected after a persisted increment, and a newly issued token is accepted.

**Deployment note:** No real schema was changed in this phase. The new mapping requires the `session_version` column to exist in the deployed `accounts` table. With the current `ddl-auto=update`, Hibernate may add it at application startup; this behavior and the database role's DDL permissions were not verified against PostgreSQL. Apply and verify this schema change under the normal deployment/change-control process before relying on persisted revocation.

### C. Last active SYSTEM ADMIN

**Root cause:** The service counted active SYSTEM ADMIN accounts without locking the rows, so concurrent requests could both observe the same count and both remove an administrator.

**Fix:** The status and role-change guards now select active SYSTEM ADMIN rows under `PESSIMISTIC_WRITE`, in stable account-ID order, and make the decision while holding those locks through the transaction.

**Regression evidence:** `LastSystemAdminConcurrencyIntegrationTest.simultaneousDeactivationCannotRemoveBothActiveSystemAdmins()` races two admin requests against an isolated H2 database and verifies exactly one request succeeds and one active SYSTEM ADMIN remains. Existing service-level tests for deactivation and demotion also pass.

### D. PATCH `updatedAt`

**Root cause:** Patient profile PATCH services converted the entity to a response before flush, so the `@PreUpdate` callback could run only after the response timestamp had already been captured. Database timestamp precision could also differ from an unnormalized nanosecond value.

**Fix:** Flush the changed profile before mapping the response in owner update, admin update, and admin status-change operations. This is the flush required to invoke `@PreUpdate`; no follow-up query was added. `AuditableEntity` timestamps are truncated to microseconds, matching PostgreSQL timestamp precision and keeping response and stored values consistent.

**Regression evidence:** `PatientProfileApiIntegrationTest.patchResponsesContainThePersistedUpdatedAtForOwnerAndAdminEndpoints()` checks all three PATCH paths against a refreshed database entity.

## Files changed

### Production

- `src/main/java/org/example/queuecarebackend/common/persistence/AuditableEntity.java` — normalize created/updated timestamps to microsecond precision.
- `src/main/java/org/example/queuecarebackend/identity/entity/Account.java` — persist session version; use dynamic updates.
- `src/main/java/org/example/queuecarebackend/identity/repository/AccountRepository.java` — locked SYSTEM ADMIN query and atomic session-version increment.
- `src/main/java/org/example/queuecarebackend/identity/repository/AuditRecordRepository.java` — audit-event count query used by regression test.
- `src/main/java/org/example/queuecarebackend/identity/security/JwtAuthenticationFilter.java` — compare access-token version with persisted account version.
- `src/main/java/org/example/queuecarebackend/identity/security/JwtService.java` — issue access tokens with session version.
- `src/main/java/org/example/queuecarebackend/identity/security/SessionRevocationService.java` — persist session revocation.
- `src/main/java/org/example/queuecarebackend/identity/service/AdministrativeUserService.java` — serialize last-admin status/role changes with row locks.
- `src/main/java/org/example/queuecarebackend/identity/service/AuditService.java` — write failed-login audit events in a new transaction.
- `src/main/java/org/example/queuecarebackend/identity/service/AuthenticationService.java` — route authentication failures to independent audit transaction.
- `src/main/java/org/example/queuecarebackend/patient/service/PatientProfileService.java` — flush before constructing PATCH responses.

### Tests

- `src/test/java/org/example/queuecarebackend/identity/AdministrativeUserServiceSecurityTest.java`
- `src/test/java/org/example/queuecarebackend/identity/AuthenticationPasswordPersistenceTest.java`
- `src/test/java/org/example/queuecarebackend/identity/FailedLoginAuditIntegrationTest.java`
- `src/test/java/org/example/queuecarebackend/identity/LastSystemAdminConcurrencyIntegrationTest.java`
- `src/test/java/org/example/queuecarebackend/identity/SessionRevocationSecurityTest.java`
- `src/test/java/org/example/queuecarebackend/patient/PatientProfileApiIntegrationTest.java`

## Validation

| Command | Result |
|---|---|
| `.\gradlew.bat clean test` | PASS |
| Full test count | 81 total; 79 passed; 0 failed; 0 errors; 2 skipped |
| `.\gradlew.bat build` | PASS |
| PostgreSQL persistence test | SKIPPED because `DB_URL` was not configured; no PostgreSQL integration claim is made |

The other skipped test, `JwtServiceSecurityTest.applicationContextBindsJwtSecretFromEnvironment()`, is gated on a JWT environment variable. It was intentionally not set or inspected for this phase. Existing H2 integration/security coverage, including IDOR, authorization, refresh-token replay, session revocation, and validation, passed as part of the full suite.

## Remaining risks and follow-up

- Verify the `session_version` column and its default/null handling on PostgreSQL before production cutover. The nullable mapping treats legacy `NULL` as version `0`.
- Verify that the deployed database role can perform the required schema update, or apply the column through the approved schema-change procedure. No migration framework or migration file was introduced.
- Run the PostgreSQL persistence and concurrent last-admin checks against a controlled PostgreSQL test database before claiming PostgreSQL-specific behavior as verified.
- Existing access tokens without a `sessionVersion` claim remain accepted as version `0` until a revocation increments the stored account version. This avoids invalidating every token at deployment, while preserving revocation after password/status/role changes and logout.
- No live login/RBAC or health probe was run because the backend was not started; endpoint behavior was covered only by automated H2 tests.

No Hospital Discovery or Booking work was started.

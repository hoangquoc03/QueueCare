# QUEUECARE — Batch 1 Implementation Proposal

**Prepared:** 2026-12-22
**Status:** Proposal only — awaiting OWNER review and approval
**Scope:** Test datasource isolation and PostgreSQL test safety for the existing 45 API foundation
**Out of scope:** Service Catalog QC-API-046–063, application/API behavior fixes, source modules, Postman execution, migration policy implementation

> This document does not implement or run any change. No source, test, Gradle, application configuration, Postman, database, migration or Git action is proposed as executed work in this review.

## 1. Objective

Prepare the first bounded implementation batch for:

1. H2 test isolation.
2. PostgreSQL integration test safety guards.
3. Explicit test datasource configuration.
4. Database identity validation before PostgreSQL test execution.
5. Prevention of accidental use of development or production databases.
6. Test cleanup and isolation.
7. Regression tests for the safety guards.

The result must keep H2 verification separate from owner-approved PostgreSQL verification.

## 2. Existing implementation and test infrastructure

### 2.1 Production datasource configuration

`src/main/resources/application.properties` currently declares:

- `spring.datasource.url=jdbc:postgresql://localhost:5432/queuecare`
- PostgreSQL driver.
- Username/password environment references.
- `spring.jpa.hibernate.ddl-auto=update`.
- Open-in-view disabled.

This source is safe to inspect but is not evidence of a safe test target.

### 2.2 PostgreSQL persistence test

`src/test/java/org/example/queuecarebackend/integration/PostgreSqlPersistenceIntegrationTest.java`:

- Uses `@SpringBootTest(webEnvironment = NONE)`.
- Uses `@Transactional`.
- Is enabled only when environment variable `DB_URL` matches `jdbc:postgresql:.+`.
- Writes Organization, Facility and Department records.
- Does not define `@DynamicPropertySource`, `@TestPropertySource`, `@ActiveProfiles`, or a datasource property override.
- Does not map `DB_URL` to `spring.datasource.url`.
- Has no database identity/production guard.

The static finding is that `DB_URL` gates test execution but does not bind the Spring datasource. It could leave the test using the fixed/default datasource or an otherwise resolved datasource.

### 2.3 H2 test infrastructure

The project has H2 as `testRuntimeOnly`.

Many integration tests already use `@SpringBootTest(properties=...)` to set H2 URLs and `spring.jpa.hibernate.ddl-auto=create-drop`. Examples include:

- `src/test/java/org/example/queuecarebackend/patient/PatientProfileApiIntegrationTest.java`
- `src/test/java/org/example/queuecarebackend/integration/HospitalDiscoveryApiIntegrationTest.java`
- `src/test/java/org/example/queuecarebackend/integration/MasterDataWriteApiIntegrationTest.java`
- `src/test/java/org/example/queuecarebackend/integration/DiscoveryRepositoryQueryTest.java`
- `src/test/java/org/example/queuecarebackend/identity/AuthenticationApiIntegrationTest.java`
- `src/test/java/org/example/queuecarebackend/identity/AdministrativeUserApiIntegrationTest.java`

`OpenApiRuntimeIntegrationTest` is an existing stronger pattern:

- Overrides datasource properties to an in-memory H2 URL.
- Sets H2 credentials as test-only values.
- Sets `create-drop`.
- Uses `@ActiveProfiles("openapi-runtime-test")`.
- Uses `DatasourceIsolationGuard`, an `ApplicationContextInitializer`, before HTTP calls.
- Verifies URL, driver and schema action through `Environment` and `DataSource` metadata.

This pattern is suitable as evidence for H2 isolation, not as proof of PostgreSQL isolation.

### 2.4 Test resources

`src/test/resources/application.properties` contains a test-only JWT secret. It does not define an isolated PostgreSQL test datasource.

There is no Flyway/Liquibase migration setup or SQL migration file visible in the reviewed project scope.

## 3. Exact files/classes likely involved

The following list is proposed for implementation planning, not a change instruction or completed change:

### 3.1 PostgreSQL test

- `src/test/java/org/example/queuecarebackend/integration/PostgreSqlPersistenceIntegrationTest.java`
  - Replace the enablement-only/DB_URL pattern with explicit test profile and datasource binding.
  - Add a fail-closed guard.
  - Ensure only the dedicated approved PostgreSQL test database may be selected.
  - Preserve the transaction and entity relationship test intent.

### 3.2 H2 test infrastructure

- `src/test/java/org/example/queuecarebackend/common/openapi/OpenApiRuntimeIntegrationTest.java`
  - Reuse its isolation guard pattern if architecture is consistent.
  - Do not treat this class as the PostgreSQL guard.

- Existing H2 integration test classes
  - Audit for consistent H2 URL, H2 driver and `create-drop` overrides.
  - No broad H2 cleanup rewrite is required unless implementation discovers a concrete inconsistency.

### 3.3 Test configuration

Likely additions or modifications:

- `src/test/resources/application-postgresql-test.properties` or an equivalent test-specific profile, if approved.
- `src/test/resources/application-h2.properties` or a narrowly scoped H2 test profile, if implementation chooses a centralized test configuration.
- A test-only Java guard class under `src/test/java/org/example/queuecarebackend/...`, if profile annotations alone are insufficient.

These filenames are proposal names only. They must not be assumed to exist.

### 3.4 Build configuration

- `build.gradle`
  - H2 and PostgreSQL dependencies are already present.
  - No dependency change is proposed for the basic isolation guard.
  - Any future Gradle test-tag/profile configuration requires explicit approval and a bounded manifest change.

### 3.5 Production configuration

- `src/main/resources/application.properties`
  - No proposed change merely to make a PostgreSQL test safe.
  - Keep development/default datasource configuration separate from test profile binding.
  - No secrets or credential values should be copied into source or tests.

## 4. Proposed implementation steps

## A. Work safely verifiable with H2

### A1. Add a dedicated H2 test profile or standardize H2 properties

Proposed steps:

- Define explicit H2 in-memory datasource properties for test contexts.
- Set `spring.datasource.driver-class-name=org.h2.Driver`.
- Set `spring.jpa.hibernate.ddl-auto=create-drop`.
- Use unique H2 database names for independent test contexts.
- Keep test JWT values test-only and out of production profiles.

Acceptance:

- A test context cannot resolve PostgreSQL driver or main PostgreSQL URL.
- H2 datasource metadata confirms H2.
- Test schema is `create-drop`.

### A2. Add H2 datasource guards

Create or reuse a pre-context guard that fails closed if:

- Active profile contains `prod`.
- Datasource URL is not `jdbc:h2:mem:...`.
- Datasource driver is not H2.
- Schema action is not `create-drop`.

The guard should stop context creation before any HTTP request or database write.

Acceptance:

- Intentional unsafe H2 test property combinations fail during context initialization.
- Existing isolated H2 tests can start only with approved H2 settings.

### A3. Centralize or standardize test cleanup

Proposed cleanup strategy:

- Prefer unique in-memory H2 database names.
- Use `create-drop` for test schema lifecycle.
- Keep `@Transactional` tests where rollback is sufficient.
- Add `@DirtiesContext` only where an application context or static external state requires context restart.
- Avoid broad cleanup code that can delete data from an external database.

Acceptance:

- A failed test cannot leave test tables in a main/default H2 context.
- H2 test contexts are isolated from each other.
- Cleanup is inside test lifecycle and never uses a general delete-all against an unknown datasource.

### A4. Add H2 guard regression tests

Add test source cases for:

- H2 URL accepted.
- PostgreSQL URL rejected in an H2-only context.
- Wrong H2/driver combination rejected.
- `prod` profile rejected.
- Wrong schema action rejected.
- Datasource metadata mismatches fail before test setup.

These are guard tests, not proof of PostgreSQL connectivity.

## B. Work requiring Owner-approved PostgreSQL

### B1. PostgreSQL test profile

Before implementation or execution:

- OWNER approves a dedicated PostgreSQL test database and schema.
- OWNER approves the test datasource identity and non-production host.
- OWNER approves credential source and least-privilege account policy.
- OWNER approves schema lifecycle: create schema, create/drop test schema, or transaction rollback.
- OWNER approves whether migration tooling/DDL policy exists.

No credential value should be copied into source or documentation.

### B2. Explicit datasource binding

Proposed implementation:

- Add a dedicated test profile.
- Bind a test-specific URL, username and password properties from environment variables or test configuration.
- Do not use `DB_URL` only as an enablement flag.
- Set `spring.datasource.url` explicitly from approved test properties.
- Set a PostgreSQL driver explicitly.
- Set schema action only to an owner-approved test-safe policy.

`DB_URL` may remain as an enablement variable only if it is also validated and separately bound to `spring.datasource.url` for the test context.

### B3. Database identity validation

Before test context startup or any test write:

- Compare the effective JDBC URL against an allowlisted test database/schema.
- Reject production hostname/name patterns.
- Reject unknown database names.
- Reject a URL that does not match the dedicated approval record.
- Verify driver and metadata URL after context startup.
- Fail closed if no approved identity is configured.

Because an owner-approved allowlist can contain server and schema identifiers, the proposal should store only names/variables needed for test execution. Secret values remain out of source and report.

### B4. PostgreSQL test cleanup

Proposed cleanup:

- Use transaction rollback for the persistence relationship test.
- Where transactions are insufficient, use a dedicated disposable schema/database.
- Never place the test in the default/local development database.
- Use test-prefixed rows and a bounded cleanup operation.
- Verify cleanup with read-only assertions only inside the test database.
- Do not enable DDL or destructive cleanup unless the guard has passed.

### B5. PostgreSQL execution

Execution is allowed only after:

- OWNER approval of dedicated database/schema.
- Guard tests pass.
- Effective datasource identity is explicitly verified.
- Safe schema/cleanup policy is approved.
- Test context cannot fall back to `application.properties` default datasource.

## 5. Safety risks and mitigations

| Risk | Severity | Mitigation |
|---|---|---|
| `DB_URL` enables test but datasource remains development/local | P0 | Explicit datasource binding plus pre-context fail-closed guard |
| Test connects to production database | P0 | Database identity allowlist and production-host/name rejection |
| Test uses `ddl-auto=update` on external database | P0 | Dedicated test profile and approved schema lifecycle |
| Test writes remain after failure | P1 | Transaction rollback/dedicated disposable schema and bounded cleanup |
| H2 behavior assumed to prove PostgreSQL isolation | P1 | Separate H2 and PostgreSQL acceptance gates |
| Credentials leak in source/log/report | P0 | Environment-only credentials; never print values or secret-bearing URLs |
| Unknown test database mapping | P1 | Fail if URL/driver/schema/identity is not approved |
| Existing H2 tests start against PostgreSQL fallback | P1 | H2-only guard in H2 test context |
| PostgreSQL test skipped silently | P1 | Report skip reason and effective profile/datasource identity, no password |

## 6. H2 verification plan

After implementation:

1. Run only H2/test-context guard tests.
2. Verify the in-memory H2 URL and H2 driver are effective.
3. Verify `create-drop`.
4. Verify `prod` and PostgreSQL URLs are rejected.
5. Verify each H2 integration test context uses a unique database name.
6. Verify no test context exposes an external PostgreSQL URL.
7. Record test source/automated evidence; do not claim PostgreSQL verification.

H2 verification acceptance:

- Unsafe context configurations fail before context initialization.
- H2 guards pass.
- Test cleanup leaves no records in the shared/default H2 context.
- PostgreSQL test is skipped or blocked without a valid approved profile.

## 7. PostgreSQL verification plan

PostgreSQL verification is later work and has an explicit approval gate.

Required gate:

- Dedicated PostgreSQL test database/schema approved by OWNER.
- Database name/host allowlist approved.
- Least-privilege credentials approved.
- Schema lifecycle and cleanup policy approved.
- Test profile and guard implementation complete.
- H2 guard tests pass.

PostgreSQL verification steps after approval:

1. Confirm the effective JDBC metadata URL matches approved test identity.
2. Confirm PostgreSQL driver.
3. Confirm no `prod` profile.
4. Confirm schema action and migration policy.
5. Run only `PostgreSqlPersistenceIntegrationTest`.
6. Verify the relationship writes are limited to the approved test identity.
7. Verify transaction rollback or dedicated-schema cleanup.
8. Record database identity and test result without credentials.

PostgreSQL verification is not assumed successful from H2 tests or static source.

## 8. Acceptance criteria

### 8.1 H2/guard implementation acceptance

- H2 test contexts use explicit H2 datasource settings.
- A pre-context guard rejects PostgreSQL/prod/default datasource fallback.
- Unsafe guard tests pass.
- Test cleanup is isolated.
- No secret value is added to source or report.
- PostgreSQL test cannot execute unless explicit approval/configuration is present.

### 8.2 Automated test acceptance

- Guard unit tests execute successfully.
- H2 context tests execute successfully.
- The PostgreSQL test is disabled or aborts safely without approval.
- Test source is retained for future PostgreSQL execution.

### 8.3 PostgreSQL acceptance

- OWNER has approved dedicated database/schema.
- Effective JDBC URL is allowlisted and observed by test.
- PostgreSQL test writes and cleanup stay inside the approved test target.
- No development or production target is used.

### 8.4 Runtime acceptance

- H2 runtime and guard behavior are verified.
- PostgreSQL runtime is verified only after approval.
- Postman/Newman remains outside Batch 1.

## 9. Rollback strategy

If implementation introduces unsafe or inconsistent behavior:

- Remove the test-profile activation and restore source data only in the bounded implementation branch.
- Disable the PostgreSQL test through the explicit approval/enablement guard.
- Keep production `application.properties` unchanged.
- Remove only test-specific configuration/assets created for Batch 1.
- Revert the guard test and profile in a bounded patch if it breaks existing H2 suites.
- Do not alter existing API behavior or PostgreSQL production datasource.
- Do not connect to a database as part of rollback validation unless the database is explicitly owner-approved.

## 10. Unresolved OWNER decisions

P1-OWNER-012: approve dedicated PostgreSQL test database/schema and execution.

Additional decisions that affect implementation scope:

- Whether `DB_URL` remains the enablement variable or is replaced by an explicit test profile flag.
- Whether test data uses transaction rollback or dedicated disposable schema.
- Whether PostgreSQL test credentials are supplied through approved environment variables.
- Whether a migration policy/tool is adopted before external PostgreSQL tests are run.
- Whether H2 test profile should be centralized or kept at per-test property level.

No implementation should infer or approve these decisions.

## 11. Recommended implementation sequence

1. Add and verify H2/test-context isolation guard work.
2. Add guard regression tests.
3. Standardize explicit H2 datasource properties.
4. Update only the PostgreSQL test activation/configuration after owner approval of test database/schema.
5. Execute H2 guard tests.
6. Stop for OWNER review.
7. Execute PostgreSQL test only after explicit approval and effective identity validation.

## 12. Final verdict

**Proposal complete — Batch 1 implementation not started.**

- H2 isolation and guard implementation can be prepared independently.
- PostgreSQL execution is blocked until P1-OWNER-012 is approved.
- H2 success is not PostgreSQL isolation proof.
- No source, test, configuration, Postman, database or migration action was executed for this report.

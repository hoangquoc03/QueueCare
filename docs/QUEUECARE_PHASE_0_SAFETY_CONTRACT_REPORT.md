# QUEUECARE — Phase 0 Safety & Contract Closure Report

**Ngay audit:** 2026-12-22
**Phuong phap:** Read-only source review
**Pham vi:** PostgreSQL test safety, auth/RBAC, master-data lifecycle, public discovery PII, patient contract, validation/error contract, database/environment, OpenAPI va documentation consistency

> Audit nay khong chay Gradle, app, test, Postman, HTTP request, migration/seed, database command hay browser. Khong doc/ghi du lieu hoac secret value. Khong commit/push va khong sua code/config/test/Postman.

## 1. Executive Summary

- **P0 PostgreSQL test safety:** UNSAFE / INSUFFICIENT STATIC ISOLATION. `DB_URL` chi dieu kien kich hoat test; no code maps `DB_URL` into `spring.datasource.url`. Test co the van su dung datasource mac dinh `jdbc:postgresql://localhost:5432/queuecare` va khong co production guard hoac database identity guard.
- Xac nhan **Facility Admin update bug**: `FacilityService.update()` kiem tra scope cua Facility voi `facilityId = null`, trong khi Facility dang duoc giu trong request Organization.
- Public `OrganizationResponse` va `FacilityResponse` hien dang duoc dung truc tiep cho anonymous discovery va tra `email`, `phone`, organization/facility IDs, status va timestamps. PII privacy chua duoc owner phe duyet.
- Patient owner list chay repository day cung `createdAt DESC`, trong luc controller default `sort=createdAt` va API/admin contract chua co allowlist chung cho patient sorting.
- Identity admin/admin-scope co dieu kien va test coverage tot, nhung mot so validation messages/role/status request van dung default English thay vi Vietnamese contract.
- Khong tim thay Flyway/Liquibase hoac migration SQL. Schema management hien phu thuoc `spring.jpa.hibernate.ddl-auto=update`.
- OpenAPI source kha nhat quan voi 45 operations, nhung mot phan test runtime va response behavior van **NOT VERIFIED** trong pham vi read-only nay.

## 2. Audit Scope and Safety Confirmation

Da kiem tra source production, test source, Gradle, application properties, Postman metadata va documentation lien quan. Da khong truy xuat hay ghi gia tri .env/Postman secret/database password/JWT token. Da khong thuc hien lenh co side effect.

## 3. Current API Inventory Snapshot

- Source chinh xac dinh 45 HTTP operations tren 9 REST controllers.
- Health/readiness, Auth, Administrative User, Organization, Facility, Department, Facility-Department, Patient owner va Patient admin.
- Hospital discovery duoc thuc hien trong public GET cua Organization/Facility/Department, khong co `/api/v1/discovery/**` rieng.
- Service Catalog chi co contract/data-model documentation; khong duoc xem la implemented API.

## 4. P0 - PostgreSQL Test Safety

### Finding P0-001

- **Title:** PostgreSQL integration test activates by DB_URL but does not bind DB_URL to datasource
- **Category:** Database/Test Safety
- **Severity:** P0
- **Evidence:**
  - `src/test/java/org/example/queuecarebackend/integration/PostgreSqlPersistenceIntegrationTest.java`
  - Class uses `@EnabledIfEnvironmentVariable(named = "DB_URL", matches = "jdbc:postgresql:.+")`.
  - No `@DynamicPropertySource`, `@TestPropertySource`, `@ActiveProfiles`, `spring.datasource.*` override or `DB_URL` lookup exists in the test class.
  - `src/main/resources/application.properties` defines the fixed default datasource `jdbc:postgresql://localhost:5432/queuecare`.
  - The test writes and flushes Organization, Facility and Department inside `@Transactional`.
- **Actual behavior:** `DB_URL` gates whether JUnit enables the test. It does not prove or configure the Spring datasource used by the test.
- **Expected behavior:** The test must require explicit isolation policy and bind one or more datasource properties to an approved test URL before Spring context startup.
- **Risk/impact:** The test can target a local/default database or a database incorrectly inferred from environment/profile configuration. It can create schema/update schema and insert test records, especially if Spring Boot enables `ddl-auto=update`.
- **Test evidence:** A static test condition exists; no `DB_URL` datasource override or isolation guard exists.
- **Runtime verification:** NOT VERIFIED.
- **Proposed resolution direction:** Add a pre-context isolation guard; require an explicit test profile; bind datasource URL/credentials to test-only properties; reject localhost, production hostnames and unknown databases unless owner-approved.
- **OWNER decision required:** YES - choose approved PostgreSQL test instance and isolation policy.

### P0 conclusion

**UNSAFE.** The finding is stronger than `INSUFFICIENT EVIDENCE` because static source proves `DB_URL` is only an enablement expression and not a Spring datasource binding. It would be unsafe to run this test or use it as PostgreSQL evidence until a datasource isolation fix is approved and implemented.

## 5. P1 - Security/RBAC Findings

### Finding P1-001

- **Title:** FACILITY ADMIN can be denied updating its assigned Facility
- **Category:** Authorization Scope
- **Severity:** P1
- **Evidence:**
  - `FacilityService.update(id, request)` obtains current Facility and target Organization.
  - Calls `ensureScope(facility.getOrganization().getId(), facility.getId())`.
  - Then calls `ensureScope(organization.getId(), null)`.
  - `AuthorizationService.ensureFacilityScope(organizationId, facilityId)` for FACILITY scope requires `facilityId != null && facilityId == account.facilityId`.
  - Passing `null` for the target-scope check rejects a FACILITY admin even if the target is that admin's own facility.
- **Actual behavior:** In source, FACILITY admin update of assigned facility can hit the `ensureScope(targetOrganizationId, null)` call and return 403. SYSTEM and ORGANIZATION admins may pass through their own scope branches.
- **Expected behavior:** Requires owner contract decision. The audit source/documentation flags this as a pending policy. No policy should be invented here.
- **Risk/impact:** Valid facility update requests may be rejected; cross-organization relationship change can interact unpredictably with scope.
- **Test evidence:** `MasterDataWriteApiIntegrationTest.organizationAndFacilityAdminsCanWriteWithinCurrentScopes()` currently expects 403 for the same-scope Facility admin update. This is consistent with the static bug, not evidence that the OWNER contract is approved.
- **Runtime verification:** NOT VERIFIED against live app; test source is H2-based.
- **Proposed resolution direction:** Define owner contract, then pass and verify current Facility and target Organization/Facility consistently.
- **OWNER decision required:** YES - may FACILITY ADMIN update its assigned Facility?

### Finding P1-002

- **Title:** Administrative patient API is SYSTEM-only in implementation
- **Category:** RBAC
- **Severity:** P1
- **Evidence:** `AdminPatientProfileController` has `ROLE_ADMIN`; `PatientProfileService` methods call `authorizationService.requireSystemAdmin()`. `PatientProfileApiIntegrationTest` verifies ORGANIZATION/FACILITY admins receive 403.
- **Actual behavior:** Only SYSTEM admin scope can use `/api/v1/admin/patients`.
- **Contract/evidence:** This behavior is implemented and test-source is present.
- **Risk/impact:** If organization/facility-scoped patient management is a hospital workflow requirement, the contract needs separate scope policy and endpoint design.
- **Runtime verification:** NOT VERIFIED.
- **OWNER decision required:** YES for whether organization/facility-level patient administration should exist.

### Finding P1-003

- **Title:** Logout behavior is broader than refresh-token matching
- **Category:** Session management
- **Severity:** P2
- **Evidence:** `AuthenticationService.logout()` finds and revokes only the supplied refresh token if present, but always calls `revokeAllForAccount(account)` and `sessionRevocationService.revokeAccountSessions(account.id)`.
- **Actual behavior:** An authenticated account can use logout with an invalid or unrelated refresh token and still revoke all own refresh tokens/sessions.
- **Risk/impact:** Session-denial-of-service by an actor holding the account's access token. It does not prove cross-account revocation because account identity is from current principal.
- **Test evidence:** Session and refresh security test sources exist, but no static evidence establishes the exact logout policy for unknown/unrelated token hashes.
- **Runtime verification:** NOT VERIFIED.
- **OWNER decision required:** YES - logout should revoke only the supplied session or all sessions? Current implementation always also revokes all.

## 6. P1 - Public Discovery Privacy

### Finding P1-004

- **Title:** Public discovery exposes direct contact and internal identifiers through shared DTOs
- **Category:** PII / Public API
- **Severity:** P1
- **Evidence:**
  - `OrganizationResponse`: id, name, email, phone, status, createdAt, updatedAt.
  - `FacilityResponse`: id, organizationId, name, address, email, phone, status, createdAt, updatedAt.
  - `DepartmentResponse`: id, facilityId, name, description, status, createdAt, updatedAt.
  - Public GET routes are permitAll in `SecurityConfig`; Organization/Facility/Department services map these DTOs directly.
  - `HospitalDiscoveryApiIntegrationTest` and repository tests use the DTO shape, but no privacy-specific public DTO is present.
- **Actual behavior:** Anonymous caller receives organization email/phone, facility address/email/phone, and internal UUID/timestamps/status.
- **Documented as public:** `QUEUECARE_HOSPITAL_DISCOVERY_API_CONTRACT.md` states observed fields but marks privacy implications as undecided.
- **Test confirmation:** Test assertions exercise response fields but do not prove OWNER-approved privacy.
- **Risk/impact:** PII and internal identifier exposure to anonymous users.
- **Runtime verification:** NOT VERIFIED.
- **Proposed recommendation for owner only:** Public DTO should likely separate discovery-safe fields from administrative fields. Which fields are public remains an owner decision.
- **OWNER decision required:** YES - decide public Organization/Facility/Department fields.

## 7. P1 - Patient Pagination/Ownership

### Finding P1-005

- **Title:** Owner patient list ignores client sort contract
- **Category:** Pagination/Sorting
- **Severity:** P1
- **Evidence:**
  - `PatientProfileController.findAll()` defaults to `sort = "createdAt"` through `@PageableDefault`.
  - `PatientProfileService.findAllForCurrentUser()` calls `findAllByAccount_IdOrderByCreatedAtDesc(accountId, pageable)`.
  - Repository method forces `createdAt DESC`, so Pageable sort is not the source of ordering.
- **Actual behavior:** Owner list is consistently repository `createdAt DESC` regardless of a Spring-sort request. Controller default ASC in name alone is not the applied behavior.
- **Expected behavior:** Requires owner contract for default ASC/DESC and allowed sort fields.
- **Risk/impact:** Contract inconsistency, wrong Postman assumptions and unstable API behavior if sort parameters are added.
- **Test evidence:** Test source verifies pagination, owner isolation and inactive profile history, but no test in the reviewed patient test source explicitly establishes sort allowlist or createdAt direction.
- **Runtime verification:** NOT VERIFIED.
- **OWNER decision required:** YES - default sort and allowlist.

### Finding P1-006

- **Title:** Patient admin list has no explicit patient sort allowlist
- **Category:** Pagination/Sorting
- **Severity:** P1
- **Evidence:** `AdminPatientProfileController.findAll()` accepts unrestricted `Pageable` and `PatientProfileService.findAllForSystemAdmin(pageable)` calls `patientProfileRepository.findAll(pageable)`.
- **Actual behavior:** Spring Data may accept repository/entity properties but no explicit allowlist or stable `id` tie-breaker is visible.
- **Risk/impact:** Invalid property may become 500/argument error; unsupported sort contract is inconsistent with discovery/admin-user contracts.
- **Test evidence:** Only owner list pagination is explicitly tested; no invalid sort/unknown property test is confirmed.
- **Runtime verification:** NOT VERIFIED.
- **OWNER decision required:** YES - sort allowlist and default.

### Finding P1-007

- **Title:** Patient ownership protection is implemented but cardinality remains an owner decision
- **Category:** PII/Ownership
- **Severity:** P1
- **Evidence:** Owner queries use `accountId + profileId`; admin APIs are SYSTEM-only; create-by-account-id from public user is absent. `PatientProfileService` does not expose accountId in owner create request.
- **Actual behavior:** Each profile is tied to an Account and owner routes only see profiles for principal account. SYSTEM admin can create for an account ID.
- **Risk/impact:** Policy for dependants, family members and representative accounts is unknown; current model cannot prove multi-party relationship semantics.
- **Test evidence:** HTTP test source covers owner isolation and anonymous denial; it does not establish family/dependent policy.
- **Runtime verification:** NOT VERIFIED.
- **OWNER decision required:** YES.

## 8. P1/P2 - Validation and Error Contract

### Finding P1-008

- **Title:** Admin and auth validation messages are inconsistent/English
- **Category:** Validation
- **Severity:** P1
- **Evidence:**
  - `AdminCreateUserRequest`, `AdminUpdateUserRequest`, `ResetPasswordRequest`, `StatusRequest` and `RolesRequest` use missing/default or mixed validation messages.
  - `DiscoveryQuerySupport` and `AdministrativeUserQuerySupport` contain English or mixed query messages.
  - `GlobalExceptionHandler` and most master-data/patient validation use Vietnamese.
- **Actual behavior:** API response language is inconsistent; field-level validation depends on Bean Validation annotation/default.
- **Risk/impact:** Postman and UI contracts cannot rely on stable message text.
- **Test evidence:** Some validation tests exist for patient, discovery and admin, but no complete contract for every DTO/enumeration/query case.
- **Runtime verification:** NOT VERIFIED.
- **OWNER decision required:** YES - set one approved error-language and message contract.

### Finding P1-009

- **Title:** Invalid sort/page/enums/UUID and malformed JSON are not uniformly documented/tested
- **Category:** Error contract
- **Severity:** P1
- **Evidence:** `GlobalExceptionHandler` handles bean validation, type mismatch, unreadable JSON, business exceptions, integrity and access denied. Discovery query support has explicit 400 conversion. Administrative query support has explicit 400 business exception. Patient and Admin DTOs rely on generic enum/message handling.
- **Actual behavior:** Envelope shape is mostly shared, but complete response behavior depends on route/controller.
- **Risk/impact:** Postman assertions may differ by status or field errors.
- **Test evidence:** Partial test source exists.
- **Runtime verification:** NOT VERIFIED.
- **OWNER decision required:** NO for standardization, but owner should approve language and status semantics.

### Finding P2-001

- **Title:** Generic handler does not expose a specific OpenAPI error schema for every route
- **Category:** OpenAPI
- **Severity:** P2
- **Evidence:** `GlobalExceptionHandler` and `ApiErrorResponse` provide runtime-like common envelope, while `DetailedApiDocumentation` documents statuses per operation. Springdoc runtime is test-source only.
- **Risk/impact:** Generated schema and route-level status declarations may drift.
- **Runtime verification:** NOT VERIFIED.
- **OWNER decision required:** NO.

## 9. Database and Environment Safety

### Finding P2-002

- **Title:** Schema management uses ddl-auto=update without migration tooling
- **Category:** Database
- **Severity:** P2
- **Evidence:**
  - `spring.jpa.hibernate.ddl-auto=update` in `application.properties`.
  - PostgreSQL driver present.
  - H2 test dependency present.
  - No Flyway/Liquibase dependency or migration/SQL file found.
- **Actual behavior:** Runtime JPA schema mutation is source-configured.
- **Risk/impact:** Staging/production schema drift, unreviewed DDL, failed upgrades and non-reproducible releases.
- **Test evidence:** No migration test or migration artifact exists.
- **Runtime verification:** NOT VERIFIED.
- **OWNER decision required:** YES - migration release policy and approved schema tool.

### Finding P2-003

- **Title:** Environment references are centralized but missing-variable behavior differs by profile
- **Category:** Configuration
- **Severity:** P2
- **Evidence:**
  - `application.properties` references DB username/password and JWT secret variables.
  - JWT secret has no main-profile fallback and is enforced in `JwtService` to at least 32 characters.
  - `application-prod.properties` is minimal and references issuer/audience variables.
  - Test properties contain test-only credentials/keys.
- **Actual behavior:** Main profile can fail if required JWT secret is missing; prod issuer/audience variables are also references without fallback.
- **Risk/impact:** Startup failure or misconfigured JWT depending on environment.
- **Runtime verification:** NOT VERIFIED; no secret values read.
- **OWNER decision required:** NO, unless owner chooses environment policy.

### Finding P2-004

- **Title:** Many H2 tests override datasource safely, but PostgreSQL test has no isolation guard
- **Category:** Test Safety
- **Severity:** P2/P0 dependency
- **Evidence:** Most `@SpringBootTest` integration tests reviewed override H2 and `create-drop`. `OpenApiRuntimeIntegrationTest` additionally includes an H2-only `ApplicationContextInitializer` guard.
- **Risk/impact:** H2 tests are structurally isolated but not PostgreSQL verified. The PostgreSQL test is the only reviewed test with no explicit override.
- **Runtime verification:** NOT VERIFIED.
- **OWNER decision required:** YES for approved PostgreSQL test instance.

## 10. Organization/Facility/Department Lifecycle

### Finding P1-010

- **Title:** Inactive hierarchy behavior is read-side implemented but write/lifecycle policy is incomplete
- **Category:** Lifecycle
- **Severity:** P1
- **Evidence:
  - Facility read requires active Organization.
  - Department read requires active Facility and active Organization.
  - Discovery repositories filter active current and ancestor entities.
  - Create/update methods do not explicitly reject inactive parent in the static call chain:
    - Facility create gets Organization but only uniqueness/scope checks.
    - Department create gets Facility and scope checks but no parent status check.
  - Organization, Facility and Department each change only their own status. No cascade or reactivation source is present.
- **Actual behavior:**
  - Public discovery hides descendants of inactive ancestors.
  - Direct writes can be limited to scope, but source does not implement inactive-parent prohibition or cascade/reactivation policy.
- **Test evidence:** H2 tests cover public hidden descendants and detail 404, but no write test establishes policy for creating under inactive parent or reactivation.
- **Runtime verification:** NOT VERIFIED.
- **Risk/impact:** DATA hierarchy can contain active child under inactive parent, with public behavior inconsistent with management behavior.
- **OWNER decision required:** YES - create under inactive parent, cascade and reactivation semantics.

### Finding P1-011

- **Title:** Cross-parent update is possible if scope checks pass
- **Category:** Parent Integrity
- **Severity:** P1
- **Evidence:** Facility update calls target Organization scope and Department update calls both old and target Facility scope. Source checks database existence and authorization but no explicit entity lifecycle/owner status policy.
- **Risk/impact:** Moving resources across parents can affect discovery visibility and scope.
- **Test evidence:** Cross-organization/facility denied tests exist for some scopes.
- **Runtime verification:** NOT VERIFIED.
- **OWNER decision required:** YES - allowed/denied parent moves and status rules.

### Finding P2-005

- **Title:** Duplicate race protection relies on check plus database unique constraints
- **Category:** Data integrity
- **Severity:** P2
- **Evidence:**
  - Organization unique normalized name/email constraints.
  - Facility unique organization_id/name_normalized.
  - Department unique facility_id/name_normalized.
  - Services also perform pre-save duplicate checks.
  - `DataIntegrityViolationException` maps to 409.
- **Actual behavior:** Race can reach unique constraint and global handler maps it to conflict.
- **Risk/impact:** Low with constraints present; email normalization/case semantics remain dependent on database collation.
- **Test evidence:** Duplicate HTTP tests exist for some master-data writes.
- **Runtime verification:** NOT VERIFIED.
- **OWNER decision required:** NO.

### Finding P2-006

- **Title:** Audit coverage is service-level, not exposed by audit query API
- **Category:** Audit
- **Severity:** P2
- **Evidence:** AuditService and AuditRecord exist; organization/facility/department/patient/auth services record actions. No audit query/report controller is present.
- **Actual behavior:** Audit events are persisted, but no API or owner policy for retention/export/access.
- **Runtime verification:** NOT VERIFIED.
- **OWNER decision required:** YES - retention and audit query permission.

## 11. OpenAPI and Documentation Consistency

- `OpenApiConfiguration` defines bearerAuth and customizes public security for auth register/login/refresh, health and public GET master-data routes.
- `DetailedApiDocumentation` declares route descriptions/status and asserts 45 operations.
- Test source `OpenApiConfigurationTest` and `OpenApiRuntimeIntegrationTest` check route inventory, public security and H2 runtime isolation.
- **Not verified:** `/api-docs`, Swagger UI and runtime response schemas.
- API contract documents align with many implemented routes, but do not create missing implementation.
- `QUEUECARE_SERVICE_CATALOG_API_CONTRACT.md` and data-model are designed-only and must not be counted as production API.
- Master audit reports static findings; previous PASS/NOT VERIFIED statements are not runtime evidence.

## 12. Owner Decision Register

| ID | Decision | Source/Doc basis | Required before |
|---|---|---|---|
| OD-01 | Public Organization/Facility email, phone, address and internal fields | Shared public DTO | Discovery privacy closure |
| OD-02 | FACILITY ADMIN may update assigned Facility | P1-001; master-data policy | Scope fix/acceptance |
| OD-03 | Write behavior under inactive Organization/Facility/Department parent | P1-010 | Lifecycle implementation |
| OD-04 | Reactivation cascades or leaves descendants inactive | P1-010 | Status policy |
| OD-05 | Deactivate Organization/Facility cascades status or only hides via discovery | P1-010 | Lifecycle implementation |
| OD-06 | Patient list default ASC/DESC and allowed sort fields | P1-005/P1-006 | Patient contract closure |
| OD-07 | Patient supports dependants/representatives or one profile per account | P1-007 | Patient domain model |
| OD-08 | Organization/FACILITY admin role may manage patient profiles | P1-002/P1-007 | RBAC closure |
| OD-09 | Error/validation language and message contract | P1-008 | Postman assertions |
| OD-10 | Logout revokes supplied refresh/session only or all account sessions | P1-003 | Auth contract closure |
| OD-11 | Auth registration status/verification policy | Existing PENDING_VERIFICATION state | Identity lifecycle |
| OD-12 | Schema migration tool and staging/production release policy | P2-002 | Database release |
| OD-13 | Approved PostgreSQL test instance and isolation policy | P0-001 | Any PostgreSQL test run |
| OD-14 | Audit retention and audit-query permission | P2-006 | Audit/report phase |

## 13. Findings Prioritization Table

| ID | Severity | Title | Static evidence | Owner decision |
|---|---|---|---|---|
| P0-001 | P0 | DB_URL enables test but does not configure datasource | Confirmed | YES |
| P1-001 | P1 | FACILITY ADMIN update scope bug | Confirmed | YES |
| P1-002 | P1 | Admin patient API SYSTEM-only | Confirmed | YES |
| P1-004 | P1 | Public DTO exposes PII/internal IDs | Confirmed | YES |
| P1-005 | P1 | Patient owner sort mismatch | Confirmed | YES |
| P1-006 | P1 | Patient admin sort allowlist absent | Confirmed | YES |
| P1-007 | P1 | Patient relationship/cardinality policy pending | Confirmed | YES |
| P1-008 | P1 | Validation/error language inconsistent | Confirmed | YES |
| P1-009 | P1 | Error edge-case contract incomplete | Partial | NO |
| P1-010 | P1 | Inactive parent lifecycle policy incomplete | Confirmed | YES |
| P1-011 | P1 | Cross-parent move policy incomplete | Confirmed | YES |
| P2-001 | P2 | OpenAPI/error schema consistency | Confirmed | NO |
| P2-002 | P2 | ddl-auto update no migrations | Confirmed | YES |
| P2-003 | P2 | Environment/profile startup behavior | Confirmed | NO |
| P2-004 | P2 | PostgreSQL test isolation/dependency on P0 | Confirmed | YES |
| P2-005 | P2 | Duplicate race relies on constraints/check | Confirmed | NO |
| P2-006 | P2 | Audit query/retention missing | Confirmed | YES |
| P3 | P3 | Overall service-catalog/booking/queue domains are outside implementation scope | Documentation-only | TBD |

## 14. Recommended Phase 0 Closure Sequence

1. Owner approves PostgreSQL test database policy and isolation guard requirements.
2. Fix test activation/datasource binding so `DB_URL` is not merely an enablement flag.
3. Owner approves public discovery PII field policy.
4. Owner decides FACILITY ADMIN update contract and lifecycle/status semantics.
5. Owner decides patient sort/default/relationship/cardinality and role scope.
6. Standardize validation/error language and route-specific status contract.
7. Add explicit HTTP/Postman regression cases for the P1 mismatches.
8. Approve database migration release strategy and stop treating `ddl-auto=update` as production release.
9. Only after these closures and an isolated PostgreSQL test, verify runtime/PostgreSQL/OpenAPI/Postman.

## 15. Files Reviewed

Key source and test files:

- `src/test/java/org/example/queuecarebackend/integration/PostgreSqlPersistenceIntegrationTest.java`
- `src/main/resources/application.properties`
- `src/main/resources/application-prod.properties`
- `src/test/resources/application.properties`
- `build.gradle`
- `src/main/java/org/example/queuecarebackend/facility/**`
- `src/main/java/org/example/queuecarebackend/department/**`
- `src/main/java/org/example/queuecarebackend/organization/**`
- `src/main/java/org/example/queuecarebackend/patient/**`
- `src/main/java/org/example/queuecarebackend/identity/**`
- `src/main/java/org/example/queuecarebackend/common/exception/GlobalExceptionHandler.java`
- `src/main/java/org/example/queuecarebackend/common/persistence/DiscoveryQuerySupport.java`
- `src/main/java/org/example/queuecarebackend/common/openapi/OpenApiConfiguration.java`
- `src/main/java/org/example/queuecarebackend/common/openapi/DetailedApiDocumentation.java`
- `src/test/java/org/example/queuecarebackend/integration/MasterDataWriteApiIntegrationTest.java`
- `src/test/java/org/example/queuecarebackend/patient/PatientProfileApiIntegrationTest.java`
- `src/test/java/org/example/queuecarebackend/common/openapi/OpenApiRuntimeIntegrationTest.java`
- `docs/QUEUECARE_MASTER_API_COMPLETENESS_AUDIT.md`
- `docs/QUEUECARE_PROJECT_AUDIT.md`
- `docs/QUEUECARE_HOSPITAL_DISCOVERY_API_CONTRACT.md`
- `docs/QUEUECARE_HOSPITAL_DISCOVERY_TEST_PLAN.md`
- `docs/QUEUECARE_ADMIN_USER_API_CONTRACT.md`
- `docs/QUEUECARE_SECURITY_HARDENING.md`
- `docs/QUEUECARE_SERVICE_CATALOG_API_CONTRACT.md`
- `docs/QUEUECARE_SERVICE_CATALOG_DATA_MODEL.md`
- `README.md`
- `HELP.md`

## 16. Explicitly Unverified Items

- PostgreSQL connection and schema state.
- PostgreSQL test execution.
- Spring Boot startup.
- Gradle build/test results.
- `/api-docs`, Swagger UI and runtime security requirements.
- HTTP status/body against a live server.
- Postman/Newman collection execution.
- Environment variable values, database credentials, JWT secret and test accounts.
- Production or staging deployment behavior.
- H2 test PASS/FAIL status in this audit.

## 17. Final Verdict

**BLOCKED - SAFETY ISSUE**

Phase 0 cannot proceed to implementation or runtime acceptance while P0-001 is unresolved. A PostgreSQL test exists that can be enabled by `DB_URL` but does not bind that variable to the actual datasource and no static database identity guard is present.

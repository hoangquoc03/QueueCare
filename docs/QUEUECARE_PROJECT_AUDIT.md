# QUEUECARE Project Audit

**Audit date:** 2026-12-17
**Repository revision:** `f54feac185037a6a2ee703acb85c71fbf3ef95f9` (`main`)
**Scope:** source, build/configuration, test sources and existing Gradle test-result XML, Postman request metadata, README, and the latest available read-only database catalog snapshot.

> **Historical snapshot:** Source descriptions, API inventories, test evidence, and findings in sections 2–12 below describe the repository as reviewed on 2026-12-17. They are retained as audit history and are not the current implementation status. The addendum below records the source/test recheck from 2026-12-19.

## Current status addendum (2026-12-19)

- The backend has **45 route mappings across 9 REST controllers**. The eight public Organization, Facility, and Department Discovery GET routes are implemented. Their supported filtering, database-side paging/counting, sort validation, and active-ancestor behavior are described in [the Discovery contract](QUEUECARE_HOSPITAL_DISCOVERY_API_CONTRACT.md); H2-backed HTTP tests exercise the routes and query behavior.
- Administrative User listing now pages account IDs in the database, applies SYSTEM/ORGANIZATION/FACILITY scope there, and loads roles for the selected page. The earlier in-memory-pagination finding F-06 is resolved by Phase 3B.4.1; see [the Administrative User API contract](QUEUECARE_ADMIN_USER_API_CONTRACT.md).
- Authentication, administrative-user, Organization/Facility/Department write, patient self-service, and Administrative Patient routes are implemented. HTTP-level tests were added for Discovery, master-data writes, authentication, and Administrative User listing/writes; test coverage is not equivalent to PostgreSQL verification or a live deployment check.
- Refresh hashes the supplied token, rejects unknown/expired/revoked tokens and inactive accounts, and rotates a usable token. Change-password revokes the account's refresh tokens and access sessions. These are source/test observations, not PostgreSQL or deployment verification.
- Original findings F-01 through F-04 (failed-login audit rollback, volatile session revocation, concurrent last-admin changes, and stale PATCH timestamps) were addressed in the [Security Hardening report](QUEUECARE_SECURITY_HARDENING.md) and verified with tests using H2. The persisted `session_version` schema and concurrency behavior still require PostgreSQL verification. F-05 (empty error details for unreadable request bodies) and F-07 (Postman environment value safety) are not resolved/verified by that report.
- `POST /api/v1/auth/logout` currently ignores whether the supplied refresh token hash is found, then revokes all refresh tokens and access sessions for the authenticated account and returns success. The desired contract for an invalid refresh token during logout remains undecided.
- OpenAPI metadata, Bearer JWT scheme, per-operation public/protected classification, and detailed documentation entries exist for all 45 operations. Static tests verify the operation inventory and documentation configuration. **Generated OpenAPI JSON and Swagger UI have not been verified at runtime.**
- Latest full Gradle test result available for this audit: **149 total, 147 passed, 0 failed, 2 skipped**. `JwtServiceSecurityTest.applicationContextBindsJwtSecretFromEnvironment()` and `PostgreSqlPersistenceIntegrationTest.persistsOrganizationFacilityAndDepartmentRelations()` were skipped. The PostgreSQL test was not run against PostgreSQL.
- Decisions or verification still open: whether FACILITY ADMIN should update an in-scope Facility; whether Facility/Department creation under an inactive parent is allowed; expected logout behavior for an invalid refresh token; whether public Discovery should expose email/phone; how Patient `Pageable` sort interacts with repository ordering; PostgreSQL migration/schema strategy instead of `ddl-auto=update`; deployment rate limiting, TLS, and CORS; and the unimplemented booking, scheduling, queue, payment, notification, and clinical workflows.

## 1. Scope and evidence limits

- Indexed 78 Java production source files; reviewed the 9 REST controllers and their service, repository, DTO, security, persistence, and exception-handling paths.
- Counted 45 handler mappings across 9 `@RestController` classes. The 10th `@RestControllerAdvice` is not counted as an API controller.
- Inspected 17 Java test files and existing XML results. Tests were **not rerun** during this audit.
- Inspected three tracked Postman collections and one tracked local environment by request name, method, URL, and variable names only. Environment values were not read or reported; Postman collections were not run.
- Did not read `.env`, access a database during this audit, mutate PostgreSQL, or start/restart the backend. The database catalog section refers to the earlier read-only inspection and is not a fresh database verification.
- No `docs/` directory existed before this audit. Findings below distinguish source evidence from behavior not verified at runtime.

## 2. Executive summary

The current backend is a small Spring Boot modular monolith with implemented Foundation, Identity/RBAC, Organization, Facility, Department, and Patient Profile packages. It has authentication, basic master-data CRUD, and owner/admin patient-profile flows. It does **not** yet implement the appointment-to-encounter-to-queue patient journey described by the product goal.

The most important source-level follow-ups before expanding business workflows are:

1. Failed-login audit writes are inside a transaction that rolls back when the service throws its authentication exception.
2. Access-session revocation is kept only in a JVM-local map; it is lost on restart and is not shared across instances.
3. Last active SYSTEM ADMIN protection uses an unlocked count-then-update pattern and can race.
4. Patient PATCH responses are constructed before transaction flush, so their `updatedAt` can be stale.
5. Malformed/unreadable request bodies intentionally return an empty `errors` array.
6. Admin user listing loads all accounts before filtering and paginating in application memory.

These are source findings, not a complete security sign-off. At the 2026-12-17 snapshot, PostgreSQL integration evidence was skipped and Postman workflows had not been executed. The current test snapshot and PostgreSQL limitation are recorded in the addendum above.

## 3. Architecture and technology

### Architecture

- Modular monolith organized by Java package: `common`, `identity`, `organization`, `facility`, `department`, and `patient`.
- Layering is controller → service → Spring Data repository → JPA entity.
- Controllers return `ApiResponse`, `ApiErrorResponse`, `PageResponse`, or `ResponseEntity`; entities are mapped to DTOs in service methods.
- No frontend source is present in this backend repository. README describes Next.js as a planned/associated frontend, not code verified here.
- No migration framework or container-based integration-test dependency is declared.

### Runtime and dependencies

| Area | Evidence |
|---|---|
| Java / build | Java 17 toolchain; Gradle wrapper; `build.gradle` |
| Application framework | Spring Boot 4.2.0; `build.gradle` |
| HTTP / validation / security / persistence | Spring MVC, Spring Validation, Spring Security, Spring Data JPA; `build.gradle` |
| Database | PostgreSQL JDBC driver at runtime; `application.properties` points to local PostgreSQL database `queuecare` |
| Test database | H2 test runtime dependency; integration tests configure isolated in-memory H2 |
| JWT | JJWT 0.12.6 API/implementation/Jackson dependencies |
| API UI | Springdoc OpenAPI WebMVC UI 3.3.0; configured docs path `/api-docs` |
| Password hashing | `BCryptPasswordEncoder(12)` in `SecurityConfig.passwordEncoder()` |

### Datasource and profiles

- `src/main/resources/application.properties` configures one PostgreSQL datasource and `spring.jpa.hibernate.ddl-auto=update`.
- Username is `${QUEUECARE_DB_USERNAME:postgres}`: if the environment variable is absent, configuration falls back to the PostgreSQL superuser name `postgres`.
- Password is `${QUEUECARE_DB_PASSWORD:}`. This audit did not read its value.
- `src/main/resources/application-prod.properties` makes JWT issuer and audience environment placeholders mandatory, but does not define a separate datasource.
- Test profiles/properties override the datasource with H2 in several `@SpringBootTest` classes.
- The prior read-only catalog inspection reported PostgreSQL 18.1, database `queuecare`, 8 public tables owned by `postgres`, and `postgres` as a superuser. This is historical inspection evidence, not revalidated for this audit.

## 4. Package/module inventory

| Package/module | Implemented source | Notes |
|---|---|---|
| Common/Foundation | API envelopes, error handling, pagination, status request, audit timestamps, health/readiness | No separate platform-level monitoring or rate-limit implementation found |
| Identity / RBAC | Register, login, refresh, logout, current account, change password, profile update, admin user management, JWT, refresh tokens, persisted per-account access-session revocation, audit events, bootstrap SYSTEM ADMIN | Roles `ROLE_USER`, `ROLE_ADMIN`; admin scopes SYSTEM/ORGANIZATION/FACILITY. Session-version PostgreSQL schema rollout remains unverified. |
| Organization | Entity, repository, service, request/response DTO, CRUD/status/deactivation | Public active list/detail; writes limited by service scope |
| Facility | Entity, repository, service, DTO, CRUD/status/deactivation, query by Organization | Public active list/detail and by-organization listing |
| Department | Entity, repository, service, DTO, CRUD/status/deactivation, query by Facility | Public active list/detail and by-facility listing |
| Patient Profile | Entity, repository, DTO, owner flows and SYSTEM ADMIN flows | UUID patient code, owner-constrained repository reads, soft status |
| Planned business modules | No matching production entities, repositories, services, controllers, or API routes found for Appointment/Booking, Doctor/Schedule, Check-in, Encounter, Service Orders/Tasks, Queue/Waiting Areas, Diagnostics, Patient Flow, Notification, or Reporting | See roadmap |

Source inventory counts: **78 Java production files, 9 REST controllers, 45 endpoint mappings, 8 service classes, 7 repository interfaces, 24 DTO files, 7 JPA entity classes, 6 enum classes, and 17 Java test files.** The 8th table in the earlier database snapshot is the `account_roles` collection table.

## 5. API inventory — historical snapshot

The endpoint statuses, test-evidence notes, and implementation gaps in this table reflect the 2026-12-17 audit snapshot. They are preserved for traceability; use the current-status addendum above for subsequent implementation changes.

Status meanings follow the task definition:

- **COMPLETED** — implementation and relevant automated test evidence exist for the stated endpoint behavior.
- **PARTIALLY_COMPLETED** — core flow exists, but a known defect, missing behavior, or material test gap remains.
- **IMPLEMENTED_NOT_VERIFIED** — source handler exists, but direct automated/runtime evidence is insufficient.
- **DEFECTIVE** — source exhibits a concrete defect for the endpoint.
- **MISSING** — no handler found.
- **DEPRECATED** — no deprecated route identified.

Security abbreviations:

- **Public** means `SecurityConfig.securityFilterChain()` permits the route without authentication.
- **Auth** means authenticated; controller/service may add a role or scope check.
- **USER** means controller requires `ROLE_USER`; owner is then checked by service/repository.
- **ADMIN + scope** means role gate at controller/security and service-level scope checks.
- Tests listed are source/result evidence. Postman coverage is not considered executed test evidence.

Controller source map (the API method names in the table are Java methods in these classes):

| Controller class | Source path |
|---|---|
| `HealthController` | `src/main/java/org/example/queuecarebackend/common/health/HealthController.java` |
| `AuthController` | `src/main/java/org/example/queuecarebackend/identity/controller/AuthController.java` |
| `AdminUserController` | `src/main/java/org/example/queuecarebackend/identity/controller/AdminUserController.java` |
| `OrganizationController` | `src/main/java/org/example/queuecarebackend/organization/controller/OrganizationController.java` |
| `FacilityController` | `src/main/java/org/example/queuecarebackend/facility/controller/FacilityController.java` |
| `DepartmentController` | `src/main/java/org/example/queuecarebackend/department/controller/DepartmentController.java` |
| `FacilityDepartmentController` | `src/main/java/org/example/queuecarebackend/department/controller/FacilityDepartmentController.java` |
| `PatientProfileController` | `src/main/java/org/example/queuecarebackend/patient/controller/PatientProfileController.java` |
| `AdminPatientProfileController` | `src/main/java/org/example/queuecarebackend/patient/controller/AdminPatientProfileController.java` |

Shared enforcement evidence: `SecurityConfig.securityFilterChain()` and `SecurityConfig.passwordEncoder()` in `src/main/java/org/example/queuecarebackend/identity/security/SecurityConfig.java`; `AuthorizationService` methods `requireAdmin`, `requireSystemAdmin`, `ensureOrganizationScope`, and `ensureFacilityScope` in `src/main/java/org/example/queuecarebackend/identity/service/AuthorizationService.java`. Each controller method delegates to the same-named service operation noted in the endpoint table or its corresponding service (`AuthenticationService`, `AdministrativeUserService`, `OrganizationService`, `FacilityService`, `DepartmentService`, or `PatientProfileService`).

| Module / API method | HTTP method + endpoint | Request → response | Status | Security / authorization evidence | Automated test evidence |
|---|---|---|---|---|---|
| Health `health` | GET `/api/v1/health` | none → `ApiResponse<Map>` | COMPLETED | Public; `SecurityConfig` permits health GET | H2 HTTP test in `ProductionJwtProfileIntegrationTest`; controller tests |
| Health `readiness` | GET `/api/v1/health/readiness` | none → status/error envelope | COMPLETED | Public; response hides connection details | H2 HTTP readiness test; `QueuecareBackendApplicationTests` |
| Auth `register` | POST `/api/v1/auth/register` | `RegisterRequest` → `AccountResponse` | PARTIALLY_COMPLETED | Public; service creates USER-default account and BCrypt hash | `ProductionJwtProfileIntegrationTest`; security/auth tests |
| Auth `login` | POST `/api/v1/auth/login` | `LoginRequest` → `TokenResponse` | PARTIALLY_COMPLETED | Public; checks hash and account status | `SecurityExceptionHandlingTest`; production-profile HTTP test |
| Auth `refresh` | POST `/api/v1/auth/refresh` | `TokenRequest` → `TokenResponse` | PARTIALLY_COMPLETED | Public; hash lookup, expiry/revocation check, token rotation | `RefreshTokenSecurityTest`; Postman replay scenario exists but was not run |
| Auth `logout` | POST `/api/v1/auth/logout` | `TokenRequest` → `ApiResponse<Void>` | PARTIALLY_COMPLETED | Auth; revokes refresh tokens and in-memory access sessions **at the 2026-12-17 snapshot**; later changed to persisted account session-version revocation | Session revocation test evidence is historical here; Postman logout workflow not run |
| Auth `me` | GET `/api/v1/auth/me` | none → `AccountResponse` | COMPLETED | Auth; `/api/v1/auth/**` requires authentication | Production-profile HTTP test |
| Auth `changePassword` | PATCH `/api/v1/auth/change-password` | `ChangePasswordRequest` → `AccountResponse` | PARTIALLY_COMPLETED | Auth; validates current hash, encodes new hash, revokes refresh/access sessions | `AuthenticationPasswordPersistenceTest` |
| Auth `updateProfile` | PATCH `/api/v1/auth/me` | `UpdateProfileRequest` → `AccountResponse` | PARTIALLY_COMPLETED | Auth; uses account ID from principal and reloads managed account | `AuthenticationPasswordPersistenceTest`; Postman scenario exists but was not run |
| Admin users `findAll` | GET `/api/v1/admin/users` | pageable → `PageResponse<AccountResponse>` | PARTIALLY_COMPLETED | `ROLE_ADMIN`; service filters by actor scope | Service security tests; Postman workflow not run |
| Admin users `findById` | GET `/api/v1/admin/users/{id}` | UUID → `AccountResponse` | PARTIALLY_COMPLETED | `ROLE_ADMIN`; service checks target scope and hides SYSTEM ADMIN from scoped admins | Service security tests |
| Admin users `create` | POST `/api/v1/admin/users` | `AdminCreateUserRequest` → `AccountResponse` | PARTIALLY_COMPLETED | `ROLE_ADMIN`; SYSTEM ADMIN required to create ADMIN; validates canonical scope | `AdministrativeUserServiceSecurityTest` |
| Admin users `update` | PATCH `/api/v1/admin/users/{id}` | `AdminUpdateUserRequest` → `AccountResponse` | PARTIALLY_COMPLETED | `ROLE_ADMIN`; scoped target check | Service tests; Postman flow not run |
| Admin users `updateStatus` | PATCH `/api/v1/admin/users/{id}/status` | `StatusRequest` → `AccountResponse` | PARTIALLY_COMPLETED | `ROLE_ADMIN`; scoped target, self-change guard, last-SYSTEM-ADMIN guard | Service tests; concurrency case not tested |
| Admin users `updateRoles` | PATCH `/api/v1/admin/users/{id}/roles` | `RolesRequest` → `AccountResponse` | PARTIALLY_COMPLETED | SYSTEM ADMIN only; scope tuple validated; last-admin guard | Service security tests |
| Admin users `resetPassword` | POST `/api/v1/admin/users/{id}/reset-password` | `ResetPasswordRequest` → `AccountResponse` | PARTIALLY_COMPLETED | `ROLE_ADMIN`; target must be in actor scope; revokes sessions | Service security tests |
| Organization `create` | POST `/api/v1/organizations` | `OrganizationRequest` → `OrganizationResponse` | PARTIALLY_COMPLETED | `ROLE_ADMIN` controller + SYSTEM ADMIN service check | Organization service and standalone controller tests |
| Organization `findAll` | GET `/api/v1/organizations` | pageable → `PageResponse<OrganizationResponse>` | IMPLEMENTED_NOT_VERIFIED | Public; active records only | Postman request exists; not run |
| Organization `findById` | GET `/api/v1/organizations/{id}` | UUID → `OrganizationResponse` | IMPLEMENTED_NOT_VERIFIED | Public; inactive record returns not found | Postman request exists; not run |
| Organization `update` | PUT `/api/v1/organizations/{id}` | `OrganizationRequest` → `OrganizationResponse` | PARTIALLY_COMPLETED | `ROLE_ADMIN`; service checks System or assigned Organization scope | Service create/duplicate tests only; update not directly verified |
| Organization `updateStatus` | PATCH `/api/v1/organizations/{id}/status` | `StatusUpdateRequest` → `OrganizationResponse` | IMPLEMENTED_NOT_VERIFIED | `ROLE_ADMIN`; service scope check | No direct automated endpoint test found |
| Organization `deactivate` | DELETE `/api/v1/organizations/{id}` | UUID → 204 | IMPLEMENTED_NOT_VERIFIED | `ROLE_ADMIN`; soft-deactivates by status with scope check | Postman request exists; not run |
| Facility `create` | POST `/api/v1/facilities` | `FacilityRequest` → `FacilityResponse` | PARTIALLY_COMPLETED | `ROLE_ADMIN`; service validates Organization scope | Service missing-parent test and standalone controller test |
| Facility `findAll` | GET `/api/v1/facilities` | pageable → `PageResponse<FacilityResponse>` | IMPLEMENTED_NOT_VERIFIED | Public; active facilities | Postman request exists; not run |
| Facility `findById` | GET `/api/v1/facilities/{id}` | UUID → `FacilityResponse` | IMPLEMENTED_NOT_VERIFIED | Public; inactive record returns not found | Postman request exists; not run |
| Facility `findByOrganization` | GET `/api/v1/organizations/{organizationId}/facilities` | UUID + pageable → page | IMPLEMENTED_NOT_VERIFIED | Public; active facilities filtered by Organization | Postman request exists; not run |
| Facility `update` | PUT `/api/v1/facilities/{id}` | `FacilityRequest` → `FacilityResponse` | PARTIALLY_COMPLETED | `ROLE_ADMIN`; checks both old and requested Organization scopes | No direct update integration test found |
| Facility `updateStatus` | PATCH `/api/v1/facilities/{id}/status` | `StatusUpdateRequest` → `FacilityResponse` | IMPLEMENTED_NOT_VERIFIED | `ROLE_ADMIN`; scope check | No direct automated endpoint test found |
| Facility `deactivate` | DELETE `/api/v1/facilities/{id}` | UUID → 204 | IMPLEMENTED_NOT_VERIFIED | `ROLE_ADMIN`; soft status change and scope check | Postman request exists; not run |
| Department `create` | POST `/api/v1/departments` | `DepartmentRequest` → `DepartmentResponse` | PARTIALLY_COMPLETED | `ROLE_ADMIN`; Facility scope check | Service missing-parent test and standalone controller test |
| Department `findAll` | GET `/api/v1/departments` | pageable → page | IMPLEMENTED_NOT_VERIFIED | Public; active departments | Postman request exists; not run |
| Department `findById` | GET `/api/v1/departments/{id}` | UUID → `DepartmentResponse` | IMPLEMENTED_NOT_VERIFIED | Public; inactive record returns not found | Postman request exists; not run |
| Department `update` | PUT `/api/v1/departments/{id}` | `DepartmentRequest` → `DepartmentResponse` | PARTIALLY_COMPLETED | `ROLE_ADMIN`; checks current and destination Facility scopes | No direct update integration test found |
| Department `updateStatus` | PATCH `/api/v1/departments/{id}/status` | `StatusUpdateRequest` → `DepartmentResponse` | IMPLEMENTED_NOT_VERIFIED | `ROLE_ADMIN`; Facility scope check | No direct automated endpoint test found |
| Department `deactivate` | DELETE `/api/v1/departments/{id}` | UUID → 204 | IMPLEMENTED_NOT_VERIFIED | `ROLE_ADMIN`; soft status change and scope check | Postman request exists; not run |
| Facility departments `findByFacility` | GET `/api/v1/facilities/{facilityId}/departments` | UUID + pageable → page | IMPLEMENTED_NOT_VERIFIED | Public; active departments filtered by Facility | Postman request exists; not run |
| Patient USER `createForCurrentUser` | POST `/api/v1/patients` | `PatientProfileCreateRequest` → `PatientProfileResponse` | COMPLETED | `ROLE_USER`; owner derived from authenticated principal, not request body | `PatientProfileApiIntegrationTest` |
| Patient USER `findAllForCurrentUser` | GET `/api/v1/patients` | pageable → page | COMPLETED | `ROLE_USER`; repository query filters by account ID | Owner isolation/pagination tests |
| Patient USER `findForCurrentUser` | GET `/api/v1/patients/{id}` | UUID → `PatientProfileResponse` | COMPLETED | `ROLE_USER`; repository query includes profile ID and account ID | IDOR/ownership tests |
| Patient USER `updateForCurrentUser` | PATCH `/api/v1/patients/{id}` | `PatientProfileUpdateRequest` → response | DEFECTIVE | `ROLE_USER`; ownership query enforced | MockMvc tests cover owner/IDOR; response timestamp defect not covered |
| Patient ADMIN `findAllForSystemAdmin` | GET `/api/v1/admin/patients` | pageable → page | COMPLETED | `ROLE_ADMIN` controller; service requires SYSTEM scope | `PatientProfileApiIntegrationTest` |
| Patient ADMIN `findForSystemAdmin` | GET `/api/v1/admin/patients/{id}` | UUID → response | COMPLETED | SYSTEM ADMIN only in service | `PatientProfileApiIntegrationTest` |
| Patient ADMIN `createForSystemAdmin` | POST `/api/v1/admin/patients` | `AdminPatientProfileCreateRequest` → response | COMPLETED | SYSTEM ADMIN only; account must exist | `PatientProfileApiIntegrationTest` |
| Patient ADMIN `updateForSystemAdmin` | PATCH `/api/v1/admin/patients/{id}` | `PatientProfileUpdateRequest` → response | DEFECTIVE | SYSTEM ADMIN only | Integration flow covers update; timestamp response defect not covered |
| Patient ADMIN `changeStatusForSystemAdmin` | PATCH `/api/v1/admin/patients/{id}/status` | `PatientProfileStatusRequest` → response | DEFECTIVE | SYSTEM ADMIN only | Integration flow covers status change; timestamp response defect not covered |

### API contract and DTO inventory

- Shared response contracts: `ApiResponse<T>`, `ApiErrorResponse`, `ApiError`, `PageResponse<T>`.
- Identity requests: `RegisterRequest`, `LoginRequest`, `TokenRequest`, `ChangePasswordRequest`, `UpdateProfileRequest`, `AdminCreateUserRequest`, `AdminUpdateUserRequest`, `StatusRequest`, `RolesRequest`, `ResetPasswordRequest`.
- Identity responses: `AccountResponse`, `TokenResponse`.
- Master data requests/responses: `OrganizationRequest/Response`, `FacilityRequest/Response`, `DepartmentRequest/Response`, shared `StatusUpdateRequest`.
- Patient requests/responses: `PatientProfileCreateRequest`, `AdminPatientProfileCreateRequest`, `PatientProfileUpdateRequest`, `PatientProfileStatusRequest`, `PatientProfileResponse`.
- Request DTOs use Jakarta validation for required fields, email/length, status, date, and phone constraints where applicable. These DTOs are evidence in `src/main/java/org/example/queuecarebackend/**/dto/`.
- No entity is returned directly by the controllers reviewed.

## 6. Security and authorization review

### Authentication

- `SecurityConfig.securityFilterChain()` permits register/login/refresh, public GET discovery routes, health, Swagger UI and API docs; other requests require authentication.
- `/api/v1/auth/**` except the three explicitly public routes is authenticated.
- Passwords use BCrypt cost 12. Login compares with `PasswordEncoder.matches`.
- `JwtService` rejects missing/blank/short secret, signs access JWTs, verifies signature, conditionally verifies configured issuer/audience, and rejects missing `exp`.
- Production profile requires the issuer/audience property placeholders. The service treats blank issuer/audience as absent; behavior when production variables are explicitly set to empty was not independently runtime-verified.
- `JwtAuthenticationFilter` reloads the account from the repository per request and uses database roles/status via `AccountPrincipal`, rather than trusting role claims alone.
- Refresh token values are stored as SHA-256 hashes, rotated on refresh, and rejected when revoked/expired.

### Authorization

- Organization writes: controller requires `ROLE_ADMIN`; service requires SYSTEM for creation and scope for update/status/deactivate.
- Facility/Department writes: controller requires `ROLE_ADMIN`; service checks the existing and requested organization/facility against the actor's scope.
- Admin-user routes require `ROLE_ADMIN`; service filters scoped users, prevents scoped admins from accessing SYSTEM ADMIN, validates canonical scope tuples, and restricts role/scope changes to SYSTEM ADMIN.
- Patient self-service derives account ownership from the principal and repository predicates; request DTOs do not provide owner reassignment.
- Admin patient methods require SYSTEM scope in the service, even where controller checks only `ROLE_ADMIN`.
- Master-data GET routes are intentionally public and return active rows for their direct list/detail methods.

### Remaining security limitations

- Historical findings F-01/F-02 on failed-login audit rollback and volatile access-session revocation were fixed in the Security Hardening phase; see the dated status addendum and linked phase report. PostgreSQL verification remains outstanding.
- No application-level login throttling/lockout workflow was found in the reviewed source. Whether a reverse proxy or other deployment control supplies throttling is **NOT VERIFIED**.
- Historical finding F-03 on concurrent last-SYSTEM-ADMIN changes was addressed with row locking and an H2 concurrency test; PostgreSQL locking behavior remains unverified.
- No role beyond `ROLE_USER`/`ROLE_ADMIN` is implemented; doctor/reception/queue/clinical permissions are not present.
- **Historical finding F-06 (2026-12-17):** Admin service listing retrieved full account tables before in-memory scope filtering/pagination. Resolved in Phase 3B.4.1 by database-side scoped ID paging and page-only role loading; see the current-status addendum.

## 7. Entity and database mapping

### Source entity model

All entity IDs inherit UUID generation from `AuditableEntity` using `GenerationType.UUID`. Mapped entities:

| Entity/table | Main relationships | Notes |
|---|---|---|
| `Account` / `accounts` | `@ElementCollection` roles in `account_roles`; organization/facility scope stored as UUID values | Unique email; account status/admin scope enums |
| `Organization` / `organizations` | Parent of Facility | Unique normalized name and email |
| `Facility` / `facilities` | Many-to-one Organization | Unique normalized name within Organization |
| `Department` / `departments` | Many-to-one Facility | Unique normalized name within Facility |
| `PatientProfile` / `patient_profiles` | Many-to-one Account | Patient code unique; owner/account field is immutable in mapping |
| `RefreshToken` / `refresh_tokens` | Many-to-one Account | Unique token hash; expiry and revoked state |
| `AuditRecord` / `security_audit_records` | Actor/organization/facility IDs stored as values | Audit actor and scope fields are not mapped as JPA relationships |

The previous read-only catalog snapshot found 8 tables including `account_roles`, PKs on all 8, and FKs for account-role, department-facility, facility-organization, patient-account, and refresh-token-account. It found no PostgreSQL sequence, user trigger, public view, or routine. That snapshot is not a fresh audit-time DB query.

### Mapping/design gaps to resolve before later modules

- `accounts.organization_id` and `accounts.facility_id` are UUID values without JPA relationships in the source model; earlier catalog inspection did not find FKs for them.
- `ddl-auto=update` runs with the datasource identity. Schema ownership/least-privilege migration is a separate security task, not part of this audit.
- Future appointments, tickets, orders and diagnostic results need deliberate unique constraints, state transitions, audit history, and concurrency controls. Do not model them as extensions of Patient Profile.
- There are no current entities for doctor, schedule/slot, appointment, encounter, queue, diagnostic order, service order/task, notification or reporting.

## 8. Test and Postman coverage

### Existing automated tests at the 2026-12-17 snapshot

The following count and coverage summary is retained as historical audit evidence. The latest full-suite result is in the current-status addendum above.

The last available Gradle XML results were timestamped **2026-12-17 14:57** and report **78 tests, 0 failures, 0 errors, 2 skipped** (76 executed successfully). This audit did not rerun them.

| Test kind | Evidence | What it establishes / limitation |
|---|---|---|
| Unit/service tests | Organization, Facility, Department, Authorization, Administrative User, Bootstrap, JWT, refresh, session revocation, validation | Mostly isolated mocks or direct service tests; they do not prove PostgreSQL behavior |
| MockMvc full-context tests | `PatientProfileApiIntegrationTest`, `SecurityExceptionHandlingTest` | Exercise HTTP/security with test context and H2, not PostgreSQL |
| Standalone MockMvc tests | `MasterDataControllerTest` | Controller response/validation paths use mocked services |
| Random-port HTTP integration | `ProductionJwtProfileIntegrationTest` | Health/readiness/register/login/me against isolated H2 |
| PostgreSQL integration | `PostgreSqlPersistenceIntegrationTest` | One relation persistence test, enabled only when `DB_URL` matches PostgreSQL; skipped in the last XML report |
| Test framework gaps | No `@DataJpaTest`, `@WebMvcTest`, Testcontainers, or PostgreSQL container dependency found | DB-backed tests use H2 except the opt-in PostgreSQL test |

### Coverage by security concern at the 2026-12-17 snapshot

The table below is historical. Subsequent security fixes and their H2 evidence are summarized in the current-status addendum and the linked Security Hardening report.

| Concern | Current evidence |
|---|---|
| Anonymous access | `SecurityExceptionHandlingTest`, patient MockMvc tests, and H2 production-profile HTTP tests |
| USER access/ownership | `PatientProfileApiIntegrationTest`; owner-filtered repository methods |
| SYSTEM ADMIN | `AdministrativeUserServiceSecurityTest`, patient profile integration tests |
| ORGANIZATION/FACILITY ADMIN | Admin-service security tests and patient-profile denial tests; broader endpoint coverage is not complete |
| IDOR | Patient profile ownership tests; admin user scope tests |
| Privilege escalation | Admin scope/role service tests, including user promotion denial |
| JWT signature/expiry/issuer/audience | `JwtServiceSecurityTest`; includes missing expiration and tampered/wrong-key cases |
| Refresh replay | `RefreshTokenSecurityTest` |
| Access-token/session revocation | `SessionRevocationSecurityTest` tests the in-memory service only; process restart/multi-instance durability is untested |
| Last SYSTEM ADMIN | Unit tests prevent single-request demotion/deactivation; concurrent requests are untested |
| Real PostgreSQL | Optional integration test was skipped; current source evidence does not establish a successful PostgreSQL integration run |

### Postman assets

- Tracked collections: `postman/QUEUECARE-Foundation-MasterData.postman_collection.json` (27 requests), `postman/QUEUECARE-Identity-RBAC.postman_collection.json` (64), and `postman/QUEUECARE-Patient-Profile.postman_collection.json` (26).
- Tracked environment: `postman/QUEUECARE-Local.postman_environment.json`.
- Metadata includes positive/negative auth, scope, replay, ownership, and master-data workflows. Collections were **not executed**, because some requests create/update test records.
- The environment has variable names for passwords and tokens. Values were deliberately not read; whether any value is a real secret or safe test placeholder is **NOT VERIFIED** and needs a separate redacted check before sharing the file.

## 9. Findings

### F-01 — Failed authentication audit event rolls back

- **Severity:** MEDIUM
- **Evidence:** `AuthenticationService.login()` is `@Transactional` and records failure before throwing `BusinessException` for invalid credentials or disallowed account state (`src/main/java/org/example/queuecarebackend/identity/service/AuthenticationService.java`, method `login`, lines 86–103). `BusinessException` extends `RuntimeException` (`src/main/java/org/example/queuecarebackend/common/exception/BusinessException.java`, class). `AuditService.record()` is transactional and joins the surrounding transaction (`src/main/java/org/example/queuecarebackend/identity/service/AuditService.java`, method `record`).
- **Impact:** Spring's default rollback semantics undo the audit insert when login fails, so the apparent failure audit path is not durable.
- **Recommendation:** Write failed-authentication events in an independent transaction or another reliable audit channel; add a persistence test that verifies an event remains after the authentication response is rejected.
- **Current status (2026-12-19):** Resolved in the Security Hardening phase using a separate transaction; the regression test passed with H2. PostgreSQL behavior was not verified.

### F-02 — Access-session revocation is volatile and process-local

- **Severity:** MEDIUM
- **Evidence:** `SessionRevocationService.invalidBeforeByAccount` is an in-memory `ConcurrentHashMap`; `revokeAccountSessions()` writes it and `isTokenCurrent()` reads it (`src/main/java/org/example/queuecarebackend/identity/security/SessionRevocationService.java`, lines 12–24). `JwtAuthenticationFilter.doFilterInternal()` relies on this check (`src/main/java/org/example/queuecarebackend/identity/security/JwtAuthenticationFilter.java`, lines 43–48). Refresh-token revocation is separately persisted through `RefreshTokenRepository`.
- **Impact:** Restarting the process clears access-session revocations; another backend instance would not see them. Previously issued access tokens can become usable again until expiry after a restart or on a different node.
- **Recommendation:** Persist a per-account session/token version or revocation timestamp in the database, or use another shared durable mechanism; test restart/multi-instance semantics. Do not treat the current unit test as proof of durability.
- **Current status (2026-12-19):** Resolved in source by persisted `accounts.session_version`; H2 tests cover revocation. PostgreSQL schema deployment/verification is still required, so this is not a PostgreSQL verification claim.

### F-03 — Last active SYSTEM ADMIN guard is race-prone

- **Severity:** MEDIUM
- **Evidence:** `AdministrativeUserService.updateStatus()` checks active SYSTEM ADMIN count before changing status (`src/main/java/org/example/queuecarebackend/identity/service/AdministrativeUserService.java`, method `updateStatus`, lines 132–150). `updateRoles()` performs a similar count then role change (lines 153–177). The count reads all accounts without a lock or atomic database constraint (methods `isLastActiveSystemAdmin` and `isLastActiveSystemAdminAfterRoleChange`, lines 273–299).
- **Impact:** Concurrent requests can each observe more than one active SYSTEM ADMIN and demote/deactivate separate accounts, potentially leaving no active SYSTEM ADMIN.
- **Recommendation:** Serialize changes with a database lock/guard row or implement an atomic invariant; add a concurrent integration test.
- **Current status (2026-12-19):** Source now locks active SYSTEM ADMIN rows for status/role changes; the concurrent integration test uses H2. PostgreSQL locking semantics have not been verified.

### F-04 — Patient PATCH response can contain the previous `updatedAt`

- **Severity:** MEDIUM
- **Evidence:** `PatientProfileService.updateForCurrentUser()`, `updateForSystemAdmin()`, and `changeStatusForSystemAdmin()` map the response before the transaction commits (`src/main/java/org/example/queuecarebackend/patient/service/PatientProfileService.java`, lines 77–84 and 116–132). `AuditableEntity.onUpdate()` changes `updatedAt` during `@PreUpdate` (`src/main/java/org/example/queuecarebackend/common/persistence/AuditableEntity.java`, lines 32–35), normally at flush.
- **Impact:** A successful PATCH can return the prior timestamp even though the row is updated at commit. Existing tests do not assert this response field.
- **Recommendation:** Flush/update the timestamp before constructing the response or return a refreshed persisted representation; add tests for both USER and ADMIN PATCH flows.
- **Current status (2026-12-19):** Resolved by flushing before mapping and normalizing timestamp precision; the HTTP integration test checks the persisted value using H2.

### F-05 — Malformed/unreadable request errors are returned as an empty list

- **Severity:** LOW
- **Evidence:** `GlobalExceptionHandler.handleUnreadableMessage()` returns `List.of()` (`src/main/java/org/example/queuecarebackend/common/exception/GlobalExceptionHandler.java`, method `handleUnreadableMessage`, lines 61–72).
- **Impact:** Invalid JSON, incompatible enum/date values, or other unreadable request bodies receive a 400 response with no field-level error detail. This is narrower than Jakarta bean-validation failures, which are mapped from `FieldError`.
- **Recommendation:** Safely map known JSON parse/type-conversion errors to a generic field/body error without exposing parser internals.

### F-06 — Admin user listing performed unbounded load before paging (historical; resolved)

- **Severity:** LOW (scalability)
- **Evidence:** `AdministrativeUserService.findAll()` calls `accountRepository.findAll()`, filters in memory, then applies the requested page (`src/main/java/org/example/queuecarebackend/identity/service/AdministrativeUserService.java`, method `findAll`, lines 66–78). Last-admin checks also read all accounts to count matching accounts.
- **Impact:** Memory, database transfer, and response latency scale with the full account population, not page size; `max-page-size` does not limit rows loaded by `findAll()`.
- **Recommendation:** Move scope filtering/counting and pagination into repository queries; add query/pagination tests.
- **Current status (2026-12-19):** Resolved in Phase 3B.4.1. The repository applies scope and pagination to account IDs, uses corresponding scoped count conditions, and loads account roles only for the selected page. The source change and API tests are documented in the current-status addendum.

### F-07 — Postman environment value safety is not verified

- **Severity:** NOT VERIFIED (risk unknown)
- **Evidence:** `postman/QUEUECARE-Local.postman_environment.json` is tracked and declares password/token-named variables. Values were not inspected.
- **Impact:** Cannot establish whether committed environment values are placeholders, synthetic test values, or credentials.
- **Recommendation:** Review locally with a redacting procedure; replace any real values with placeholders and keep real credentials in an ignored local environment file. Do not paste values into an issue or report.

## 10. Previously observed behavior requiring follow-up

| Observation | Source-based conclusion |
|---|---|
| Patient PATCH response has old `updatedAt` | **Confirmed by source path:** response mapping happens before transaction flush while timestamp changes in `@PreUpdate`; see F-04. |
| Validation errors array empty | **Partially explained:** malformed/unreadable JSON explicitly returns an empty list. Bean-validation field errors are handled separately. If the reported request was a valid JSON body with invalid constraints, exact cause is **NOT VERIFIED** without its sanitized request and response. |
| Admin patient list once empty while detail worked, then list had records | **NOT VERIFIED:** source uses `findAll(pageable)` for SYSTEM ADMIN list and `findById(id)` for detail; the source alone does not establish why a specific runtime list was empty or changed. Potential inputs such as page/sort/filter, test-data timing, environment, or database visibility need runtime evidence. |

## 11. Missing API and business capabilities

No current endpoint was found for:

- Search/discovery filters by location, service, or specialty.
- Facility working hours and service availability.
- Medical service catalog/categories/pricing and facility-service association.
- Doctor profiles, doctor-account linkage, specialty, facility/department assignment.
- Doctor schedules, available slots, exceptions, breaks, leave, or capacity.
- Appointment/booking, cancellation, rescheduling, history, idempotency, or no-show handling.
- Payment/deposit.
- Patient check-in.
- Encounter lifecycle.
- Service order and service task execution.
- Queue/ticket/waiting-area management, call-next/recall/skip/transfer.
- Lab/imaging orders, diagnostic results and verification.
- Patient-flow aggregate.
- Notification providers.
- Reporting/statistics.

## 12. Readiness and next action

The repository is suitable to continue **incremental development on isolated code/tests**, but the business workflow is not complete and should not be described as production-ready. Before the first new booking workflow:

1. Confirm or accept the source findings F-01 through F-06 and prioritize security/audit fixes.
2. Decide whether the access-session revocation durability requirement is single-instance-only or must survive restarts/multiple instances.
3. Define actor/permission policy for Doctor, Receptionist, Queue Staff, and clinical staff without adding them as roles implicitly.
4. Resolve schema ownership / application-role migration as a separate task, since current `ddl-auto=update` runs using datasource credentials and the current fallback is `postgres`.
5. Approve the roadmap in `QUEUECARE_IMPLEMENTATION_ROADMAP.md` before implementing a module.

**Audit verdict:** Core identity, master data, and patient profile code exists with useful automated coverage, but several correctness/security and verification gaps remain. **Not a system-wide security sign-off.**

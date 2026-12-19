# QUEUECARE Backend — Master API Completeness Audit

**Audit date:** 2027-01-22
**Mode:** Static, read-only source and documentation review
**Verdict:** **ACCEPT WITH FOLLOW-UP**

## 1. Executive summary

The current backend contains a single Spring Boot API application with five implemented business areas: identity/authentication and administrative users, organizations, facilities, departments, and patient profiles. Nine REST controllers define **45 operations**: 17 GET, 11 POST, 3 PUT, 11 PATCH, and 3 DELETE. The OpenAPI source describes 45 operations and classifies 13 as public and 32 as protected.

The Service Catalog API and data model exist only as design documents. Doctor/staff profiles, schedules, appointments, booking, check-in/encounter, queue, clinical orders, diagnostics, payments, notifications, and reporting are not implemented in the inspected production source. Existing README feature descriptions include several of these future capabilities and should be read as roadmap/product vision, not delivered API functionality.

Source inventory found **152 test annotations in 27 Java test files**. This is not a test result: no tests, build, backend startup, Postman request, browser session, or database connection was performed during this audit. Fourteen `@SpringBootTest` classes declare H2 test datasources; one additional PostgreSQL persistence test is conditionally enabled. The actual environment condition for that test was intentionally not inspected.

Before production data is used, resolve the schema-management approach (`ddl-auto=update` is configured in the normal application properties), confirm production database migration/role ownership, and close the open security/privacy and scope decisions in this report. Runtime, PostgreSQL, deployment TLS/CORS/rate limiting, and actual Postman environment readiness remain unverified.

## 2. Scope, evidence, and safety

### Reviewed

- Gradle build and Java source under `src/main/java`.
- Nine REST controllers, request/response DTOs, services, repositories, entities, security, exception handling, and OpenAPI customization.
- Test source under `src/test/java`, including H2 isolation configuration and the conditional PostgreSQL test.
- `application.properties`, safe datasource/schema/OpenAPI property names, and the existence of the production profile file. Secret-valued properties were not inspected.
- Postman collection request method/path metadata only. Postman environment values, request credentials/tokens, and bodies were not inspected.
- Existing project, API, and Service Catalog documents as documentation evidence only; they were not treated as proof of runtime behavior.

### Not performed

- No application startup, API call, Postman run, browser rendering, Gradle test/build, PostgreSQL access, other database access, or external service call.
- No reading of `.env`, live environment variable values, credentials, passwords, JWTs, refresh tokens, or real account data.
- No source/test/configuration/documentation changes other than this requested audit report.
- No commit, push, stash, reset, or revert.

### Evidence labels

- **Source-confirmed:** visible in the current production/test source.
- **Documented:** stated in a repository document; not independently runtime-verified.
- **Not verified:** requires executing the application, test suite, Postman, a database, or deployment checks.
- HTTP statuses and schemas in the operation inventory are **OpenAPI source declarations**, not observed runtime responses.

## 3. Application and service architecture

### Service catalog

The repository is a single deployable Spring Boot application, not a set of independently deployed microservices. Business packages are internal modules in the modular monolith.

| Service/module | Port | Category | Purpose | Status |
|---|---:|---|---|---|
| QueueCare Backend | 8080 (configured) | API and business application | REST API, authentication/authorization, master data, patient profiles, persistence, health and OpenAPI | Implemented; runtime not started in this audit |
| Common infrastructure | Same application | Infrastructure | API/error envelopes, persistence base types, health, security support, audit and OpenAPI | Shared code; not independently deployed |

Build evidence: [build.gradle](../build.gradle) declares Java 17, Spring Boot 4.2.0, MVC, JPA, validation, Spring Security, Springdoc 3.3.0, JJWT 0.12.6, PostgreSQL as runtime-only, and H2 as test-runtime-only. No Gradle subproject was identified in the inspected root build.

### Module implementation status

| Area | Production source present | Assessment |
|---|---|---|
| Identity, authentication, authorization, administrative users | Yes | Implemented API, services, persistence, JWT and RBAC |
| Organization | Yes | Implemented master-data API and persistence |
| Facility | Yes | Implemented master-data API and persistence |
| Department | Yes | Implemented master-data API and persistence |
| Patient Profile | Yes | Implemented owner and SYSTEM ADMIN APIs |
| Audit records | Partial | Entity/repository/service and security events exist; no general audit-query API was identified |
| Health/readiness | Yes | Two custom endpoints; readiness checks the configured datasource |
| OpenAPI/Swagger | Yes in source | Manual operation documentation/customization and isolated H2 test source exist; runtime not exercised here |
| Service Catalog | No production source | Design only; see [API contract](QUEUECARE_SERVICE_CATALOG_API_CONTRACT.md) and [data model](QUEUECARE_SERVICE_CATALOG_DATA_MODEL.md) |
| Doctor/staff, schedule, appointment, queue, clinical workflow, payment, notification, reporting | No production source identified | Roadmap/future scope, not available API functionality |
| Frontend | Not in this repository | README refers to a planned/associated frontend; no frontend source was audited |

### Data and persistence conventions

Seven JPA entity classes were identified: `Account`, `RefreshToken`, `AuditRecord`, `Organization`, `Facility`, `Department`, and `PatientProfile`. Roles are stored as an account role collection/enum rather than a separate Role/Permission domain. A separate service catalog, doctor, schedule, appointment, payment, or queue entity was not identified.

Parent-child persistence is represented by JPA relationships for Facility→Organization, Department→Facility, PatientProfile→Account, and RefreshToken→Account. Account organization/facility scope and audit actor identifiers are scalar UUID values; they are not modeled as JPA associations in the inspected entities. This makes service-level scope validation important and leaves referential-integrity decisions for those fields to be confirmed.

Organizations, facilities, departments, accounts, and patient profiles use status fields rather than hard-delete API behavior. The three DELETE routes documented below are soft-deactivation operations returning 204. Unique constraints cover account email and several master-data identifiers/names; the refresh-token hash is unique. No `@Version` optimistic-lock field or broad explicit non-unique index strategy was identified. A pessimistic account lock is present for the last SYSTEM ADMIN protection.

`application.properties` points to a PostgreSQL datasource and configures Hibernate `ddl-auto=update`. No Flyway/Liquibase dependency or SQL migration file was found in the inspected source tree. The PostgreSQL schema/data state was not accessed. See operational risks in Section 10.

## 4. Communication, contracts, and DTOs

### Communication patterns

- **External API:** synchronous HTTP/JSON REST under `/api/v1`.
- **Internal calls:** synchronous controller → service → Spring Data repository calls.
- **Database:** JPA/Hibernate; configured PostgreSQL at normal runtime. H2 is test-only.
- **Async messaging, inter-service REST clients, service discovery, gateway aggregation, retries/circuit breakers:** none identified in the inspected application source.
- **Serialization:** Spring MVC/Jackson JSON; request and response DTOs are predominantly Java records.
- **Errors:** common `ApiResponse` success envelope and `ApiErrorResponse` error envelope through the exception handler/security response handling. Validation and business errors map to client status codes; unexpected failures map to 500. Health readiness returns a generic database-unavailable error rather than connection details.
- **Audit:** synchronous audit service calls are present for selected identity/security operations; no message broker or asynchronous audit path was identified.

### DTO and contract inventory

Representative immutable Java-record request DTOs include `RegisterRequest`, `LoginRequest`, `TokenRequest`, `ChangePasswordRequest`, `UpdateProfileRequest`, administrative-user request DTOs, `OrganizationRequest`, `FacilityRequest`, `DepartmentRequest`, patient-profile request DTOs, `StatusUpdateRequest`, and role/status requests.

Representative responses are `TokenResponse`, `AccountResponse`, `OrganizationResponse`, `FacilityResponse`, `DepartmentResponse`, `PatientProfileResponse`, `ApiResponse`, `ApiErrorResponse`, and `PageResponse`. Password hashes are not part of `AccountResponse`.

Validation uses Jakarta Bean Validation on request bodies (`@Valid`) and DTO constraints. Examples include email format, required values, bounded names, and password lengths. Discovery and administrative-user query parsing adds explicit scalar cardinality, pagination, sorting, and filter rules. Patient `Pageable` handling uses Spring's resolver rather than the stricter raw-query parser used for Discovery/Admin User.

OpenAPI is generated/customized by Springdoc and `DetailedApiDocumentation`; there is no separate checked-in OpenAPI YAML/JSON contract identified. The documentation source declares 45 operations and has a startup-time count invariant. The focused OpenAPI runtime test source declares an explicit H2 in-memory datasource, H2 driver, `create-drop`, random HTTP port, and datasource guard before its documented HTTP requests. It was not run in this audit. No browser-rendered Swagger verification is claimed.

### Management and observability endpoints

| Application | Endpoint | Purpose | Observability |
|---|---|---|---|
| QueueCare Backend | `GET /api/v1/health` | Application liveness-style response | Custom endpoint; not Spring Actuator |
| QueueCare Backend | `GET /api/v1/health/readiness` | Checks datasource connectivity and reports generic ready/unavailable status | Custom endpoint; failure log records SQLState/error code |
| QueueCare Backend | `GET /api-docs` | OpenAPI JSON | Springdoc configuration |
| QueueCare Backend | `GET /swagger-ui.html` | Swagger UI entrypoint/redirect | Springdoc static resources |

No Actuator metrics endpoint, Prometheus export, custom metrics registration, or tracing integration was identified. The health controller's method behavior has unit-test source; an HTTP-layer health/readiness probe was not executed in this audit.

### Service technology matrix

| Service | Web | Data access | Discovery | Gateway | Health | Cache | Metrics |
|---|---|---|---|---|---|---|---|
| QueueCare Backend | Spring MVC | Spring Data JPA/Hibernate | None identified | None identified | Custom health/readiness | None identified | None identified |
| Internal business modules | Same MVC application | Shared JPA datasource/repositories | Not applicable | Not applicable | Shared application endpoints | None identified | None identified |

### Primary request flow

<!-- mermaid-checked: every participant uses `participant Id as "Label"`, no \n in aliases/messages/notes, every alt/opt/loop closed by end, no `:` inside any alias -->
```mermaid
sequenceDiagram
    participant Client as "API Client"
    participant Security as "Spring Security and JWT Filter"
    participant Controller as "REST Controller"
    participant Service as "Application Service"
    participant Repository as "Spring Data JPA"
    participant Database as "Configured Database"

    Client->>Security: HTTP request with optional Bearer JWT
    alt Protected route with missing or invalid session
        Security-->>Client: 401 or 403 error envelope
    else Valid protected session
        Security->>Repository: Load account from JWT subject
        Repository->>Database: Read account and current session version
        Database-->>Repository: Account state
        Repository-->>Security: Current account principal
        Security->>Controller: Continue authenticated request
        Controller->>Service: Call use case with validated DTO or query
        Service->>Repository: Apply scope checks and persistence query
        Repository->>Database: Execute JPA query or transaction
        Database-->>Repository: Entity or page
        Repository-->>Service: Mapped persistence result
        Service-->>Controller: Response DTO
        Controller-->>Client: JSON response envelope and HTTP status
    end
```

No inter-service aggregation, asynchronous flow, external-service fallback, or message broker is represented because none was identified in source.

## 5. API surface and completeness

### Operation count and security classification

The route count is derived from the nine current controller mappings:

| Method | Count |
|---|---:|
| GET | 17 |
| POST | 11 |
| PUT | 3 |
| PATCH | 11 |
| DELETE | 3 |
| **Total** | **45** |

OpenAPI source classification is 13 public and 32 protected. Public operations are health/readiness (2), register/login/refresh (3), and public organization/facility/department discovery/detail reads (8). All other operations require authentication/authorization according to the security configuration. This is static source evidence only; generated runtime JSON was not fetched in this audit.

### Inventory notation

- **Success/error codes** below are the codes declared by `DetailedApiDocumentation`, not runtime observations.
- `A<T>` means `ApiResponse<T>`; `Page<T>` means the common paged response; errors use `ApiErrorResponse`.
- `Open` means no authentication; `USER`/`ADMIN` denotes the required role plus service-level scope rules described in Section 7.
- `H2 HTTP` identifies a relevant HTTP integration-test source. Test-source presence does not mean tests passed.
- All three DELETE operations are soft-deactivation, HTTP 204, with no response body/schema documented.

### 45-operation inventory

| # | Method and full path | Access | Request/query → response | Declared success; documented errors | Test-source evidence |
|---:|---|---|---|---|---|
| 1 | GET `/api/v1/health` | Open | None → `A<Map<String,String>>` | 200; no error response declared | `QueuecareBackendApplicationTests` directly tests controller method |
| 2 | GET `/api/v1/health/readiness` | Open | None → `A<Map<String,String>>` or `ApiErrorResponse` | 200/503 | Direct controller-method tests; no HTTP runtime probe performed |
| 3 | POST `/api/v1/auth/register` | Open | `RegisterRequest` → `A<AccountResponse>` | 201; 400, 409, 500 | `ProductionJwtProfileIntegrationTest` HTTP source |
| 4 | POST `/api/v1/auth/login` | Open | `LoginRequest` → `A<TokenResponse>` | 200; 400, 401, 403, 500 | `AuthenticationApiIntegrationTest`, security/profile tests |
| 5 | POST `/api/v1/auth/refresh` | Open | `TokenRequest` → `A<TokenResponse>` | 200; 400, 401, 500 | `AuthenticationApiIntegrationTest` |
| 6 | POST `/api/v1/auth/logout` | Authenticated | `TokenRequest` → `A<Void>` | 200; 400, 401, 500 | `AuthenticationApiIntegrationTest` |
| 7 | GET `/api/v1/auth/me` | Authenticated | None → `A<AccountResponse>` | 200; 401, 500 | `AuthenticationApiIntegrationTest`, session/security tests |
| 8 | PATCH `/api/v1/auth/change-password` | Authenticated | `ChangePasswordRequest` → `A<AccountResponse>` | 200; 400, 401, 404, 500 | `AuthenticationApiIntegrationTest`, password persistence tests |
| 9 | PATCH `/api/v1/auth/me` | Authenticated | `UpdateProfileRequest` → `A<AccountResponse>` | 200; 400, 401, 404, 500 | `AuthenticationApiIntegrationTest` |
| 10 | GET `/api/v1/admin/users` | ADMIN; caller scope | `page`, `size`, repeatable `sort` → `A<Page<AccountResponse>>` | 200; 400, 401, 403, 500 | `AdministrativeUserApiIntegrationTest` |
| 11 | GET `/api/v1/admin/users/{id}` | ADMIN; caller scope | Path `id` → `A<AccountResponse>` | 200; 400, 401, 403, 404, 500 | `AdministrativeUserApiIntegrationTest` |
| 12 | POST `/api/v1/admin/users` | ADMIN; validated target scope | `AdminCreateUserRequest` → `A<AccountResponse>` | 201; 400, 401, 403, 409, 500 | `AdministrativeUserWriteApiIntegrationTest` |
| 13 | PATCH `/api/v1/admin/users/{id}` | ADMIN; caller scope | Path `id`, `AdminUpdateUserRequest` → `A<AccountResponse>` | 200; 400, 401, 403, 404, 500 | `AdministrativeUserWriteApiIntegrationTest` |
| 14 | PATCH `/api/v1/admin/users/{id}/status` | ADMIN; caller scope/last-admin guard | Path `id`, `StatusRequest` → `A<AccountResponse>` | 200; 400, 401, 403, 404, 409, 500 | `AdministrativeUserWriteApiIntegrationTest`, last-admin test |
| 15 | PATCH `/api/v1/admin/users/{id}/roles` | SYSTEM ADMIN | Path `id`, `RolesRequest` → `A<AccountResponse>` | 200; 400, 401, 403, 404, 409, 500 | `AdministrativeUserWriteApiIntegrationTest`, service security tests |
| 16 | POST `/api/v1/admin/users/{id}/reset-password` | ADMIN; caller scope | Path `id`, `ResetPasswordRequest` → `A<AccountResponse>` | 200; 400, 401, 403, 404, 500 | `AdministrativeUserWriteApiIntegrationTest` |
| 17 | POST `/api/v1/organizations` | ADMIN; SYSTEM ADMIN create rule | `OrganizationRequest` → `A<OrganizationResponse>` | 201; 400, 401, 403, 409, 500 | `MasterDataWriteApiIntegrationTest`, controller validation test |
| 18 | GET `/api/v1/organizations` | Open | `page`, `size`, `sort`, `keyword` → `A<Page<OrganizationResponse>>` | 200; 400, 500 | `HospitalDiscoveryApiIntegrationTest` |
| 19 | GET `/api/v1/organizations/{id}` | Open | Path `id` → `A<OrganizationResponse>` | 200; 400, 404, 500 | `HospitalDiscoveryApiIntegrationTest` |
| 20 | PUT `/api/v1/organizations/{id}` | ADMIN; organization scope | Path `id`, `OrganizationRequest` → `A<OrganizationResponse>` | 200; 400, 401, 403, 404, 409, 500 | `MasterDataWriteApiIntegrationTest` |
| 21 | PATCH `/api/v1/organizations/{id}/status` | ADMIN; organization scope | Path `id`, status DTO → `A<OrganizationResponse>` | 200; 400, 401, 403, 404, 500 | `MasterDataWriteApiIntegrationTest` |
| 22 | DELETE `/api/v1/organizations/{id}` | ADMIN; organization scope | Path `id` → no body | 204; 401, 403, 404, 500 | `MasterDataWriteApiIntegrationTest` |
| 23 | POST `/api/v1/facilities` | ADMIN; organization scope | `FacilityRequest` → `A<FacilityResponse>` | 201; 400, 401, 403, 404, 409, 500 | `MasterDataWriteApiIntegrationTest`, controller validation test |
| 24 | GET `/api/v1/facilities` | Open | `page`, `size`, `sort`, `keyword`, `address` → `A<Page<FacilityResponse>>` | 200; 400, 500 | `HospitalDiscoveryApiIntegrationTest` |
| 25 | GET `/api/v1/facilities/{id}` | Open | Path `id` → `A<FacilityResponse>` | 200; 400, 404, 500 | `HospitalDiscoveryApiIntegrationTest` |
| 26 | GET `/api/v1/organizations/{organizationId}/facilities` | Open | Path `organizationId`; `page`, `size`, `sort`, `keyword`, `address` → `A<Page<FacilityResponse>>` | 200; 400, 404, 500 | `HospitalDiscoveryApiIntegrationTest` |
| 27 | PUT `/api/v1/facilities/{id}` | ADMIN; current and requested organization scope | Path `id`, `FacilityRequest` → `A<FacilityResponse>` | 200; 400, 401, 403, 404, 409, 500 | `MasterDataWriteApiIntegrationTest` |
| 28 | PATCH `/api/v1/facilities/{id}/status` | ADMIN; facility scope | Path `id`, status DTO → `A<FacilityResponse>` | 200; 400, 401, 403, 404, 500 | `MasterDataWriteApiIntegrationTest` |
| 29 | DELETE `/api/v1/facilities/{id}` | ADMIN; facility scope | Path `id` → no body | 204; 401, 403, 404, 500 | `MasterDataWriteApiIntegrationTest` |
| 30 | POST `/api/v1/departments` | ADMIN; facility scope | `DepartmentRequest` → `A<DepartmentResponse>` | 201; 400, 401, 403, 404, 409, 500 | `MasterDataWriteApiIntegrationTest`, controller validation test |
| 31 | GET `/api/v1/departments` | Open | `page`, `size`, `sort`, `keyword` → `A<Page<DepartmentResponse>>` | 200; 400, 500 | `HospitalDiscoveryApiIntegrationTest` |
| 32 | GET `/api/v1/departments/{id}` | Open | Path `id` → `A<DepartmentResponse>` | 200; 400, 404, 500 | `HospitalDiscoveryApiIntegrationTest` |
| 33 | PUT `/api/v1/departments/{id}` | ADMIN; current and requested facility scope | Path `id`, `DepartmentRequest` → `A<DepartmentResponse>` | 200; 400, 401, 403, 404, 409, 500 | `MasterDataWriteApiIntegrationTest` |
| 34 | PATCH `/api/v1/departments/{id}/status` | ADMIN; facility scope | Path `id`, status DTO → `A<DepartmentResponse>` | 200; 400, 401, 403, 404, 500 | `MasterDataWriteApiIntegrationTest` |
| 35 | DELETE `/api/v1/departments/{id}` | ADMIN; facility scope | Path `id` → no body | 204; 401, 403, 404, 500 | `MasterDataWriteApiIntegrationTest` |
| 36 | GET `/api/v1/facilities/{facilityId}/departments` | Open | Path `facilityId`; `page`, `size`, `sort`, `keyword` → `A<Page<DepartmentResponse>>` | 200; 400, 404, 500 | `HospitalDiscoveryApiIntegrationTest` |
| 37 | POST `/api/v1/patients` | USER; owner from principal | `PatientProfileCreateRequest` → `A<PatientProfileResponse>` | 201; 400, 401, 403, 500 | `PatientProfileApiIntegrationTest` |
| 38 | GET `/api/v1/patients` | USER; owner from principal | Spring `page`, `size`, `sort` → `A<Page<PatientProfileResponse>>` | 200; 400, 401, 403, 500 | `PatientProfileApiIntegrationTest` |
| 39 | GET `/api/v1/patients/{id}` | USER; owner-scoped | Path `id` → `A<PatientProfileResponse>` | 200; 400, 401, 403, 404, 500 | `PatientProfileApiIntegrationTest` |
| 40 | PATCH `/api/v1/patients/{id}` | USER; owner-scoped | Path `id`, `PatientProfileUpdateRequest` → `A<PatientProfileResponse>` | 200; 400, 401, 403, 404, 500 | `PatientProfileApiIntegrationTest` |
| 41 | GET `/api/v1/admin/patients` | ADMIN; service requires SYSTEM ADMIN | Spring `page`, `size`, `sort` → `A<Page<PatientProfileResponse>>` | 200; 400, 401, 403, 500 | `PatientProfileApiIntegrationTest` |
| 42 | GET `/api/v1/admin/patients/{id}` | ADMIN; service requires SYSTEM ADMIN | Path `id` → `A<PatientProfileResponse>` | 200; 400, 401, 403, 404, 500 | `PatientProfileApiIntegrationTest` |
| 43 | POST `/api/v1/admin/patients` | ADMIN; service requires SYSTEM ADMIN | `AdminPatientProfileCreateRequest` → `A<PatientProfileResponse>` | 201; 400, 401, 403, 404, 500 | `PatientProfileApiIntegrationTest` |
| 44 | PATCH `/api/v1/admin/patients/{id}` | ADMIN; service requires SYSTEM ADMIN | Path `id`, `PatientProfileUpdateRequest` → `A<PatientProfileResponse>` | 200; 400, 401, 403, 404, 500 | `PatientProfileApiIntegrationTest` |
| 45 | PATCH `/api/v1/admin/patients/{id}/status` | ADMIN; service requires SYSTEM ADMIN | Path `id`, `PatientProfileStatusRequest` → `A<PatientProfileResponse>` | 200; 400, 401, 403, 404, 500 | `PatientProfileApiIntegrationTest` |

### Query contract assessment

| Endpoint family | Source behavior |
|---|---|
| Organization discovery | `page=0`, `size=20`, `sort=name,asc`; size 1–100; sort only `name,asc` or `name,desc`; optional trimmed `keyword` up to 150 code points; blank filter absent; repeated scalar parameters return 400; unknown parameters ignored |
| Facility discovery and organization-scoped facility collection | Same pagination/sort; optional trimmed `keyword` up to 150 and `address` up to 500; no `address` on unrelated endpoints |
| Department discovery and facility-scoped department collection | Same pagination/sort; optional trimmed `keyword` up to 150; no `address` |
| Administrative users | `page=0`, `size=20`, size 1–100; repeatable `sort` with an explicit field allowlist, asc/desc, duplicate fields rejected; stable ascending `id` tie-breaker; no search filter; unknown query params ignored |
| Patient and Admin Patient collections | Spring `Pageable`, default page 0/size 20/sort `createdAt,asc`, resolver normalizes invalid/negative page and size and caps size at 100; no application-specific sort allowlist. Owner query repository also has a fixed `createdAt` descending ordering, so requested/default sort interaction needs an explicit contract decision and a focused runtime assertion |
| Detail and non-collection operations | Path variables/body only unless otherwise stated in the operation row |

The custom OpenAPI source explicitly replaces Springdoc's synthetic `queryParameters`/`pageable` parameters with documented parameters. OpenAPI configuration/test source covers type/default/bound/enum and operation/security assertions. These assertions were not executed here, and generated `/api-docs` output remains **not verified**.

## 6. Authorization and privacy

| Caller | Implemented access model | Key constraints |
|---|---|---|
| Anonymous | Health/readiness, registration/login/refresh, active public Organization/Facility/Department discovery/detail reads | Discovery returns active entities under active parent hierarchy |
| USER | Authentication self-service and own patient-profile endpoints | Patient account ownership is derived from authenticated principal; foreign IDs are hidden as 404 |
| FACILITY ADMIN | `ROLE_ADMIN` routes subject to service scope checks | Administrative-user list is facility-scoped; target organization/facility IDs do not authorize an expanded scope |
| ORGANIZATION ADMIN | `ROLE_ADMIN` routes subject to service scope checks | Administrative-user list is organization-scoped and excludes SYSTEM ADMIN accounts |
| SYSTEM ADMIN | Global administrative scope, role changes, admin patient management | Last active SYSTEM ADMIN protections use a pessimistic account lock |

JWT filter source validates the signed token, loads the current `Account` by subject from the repository, and checks session version before building the principal. Thus current account status/roles/session version are not taken solely from stale role claims in a long-lived principal.

No separate fine-grained permission entity or `ROLE_DOCTOR`/clinical role was identified. For master-data create/update, caller-supplied parent IDs are checked by application services; Patient Profile ownership is principal-derived. This is positive source evidence, not a full penetration test.

**Privacy follow-up:** public Organization and Facility response DTOs include contact email/phone fields. Confirm that these fields are intentionally public and approved for disclosure; consider public-specific DTOs if the product/privacy owner does not approve their exposure. Public Department responses do not imply an approval decision for contact details.

**Security controls not established by this repository audit:** TLS termination, production CORS allowlist, edge/API rate limiting, secret-manager integration, and deployment network policy. Their absence from application source does not prove they are absent from deployment; deployment evidence was not inspected.

## 7. Module-by-module completeness and quality

### Identity, authentication, and administrative users — implemented

- Registration/login/refresh/logout, current-account/profile, change password, administrative user CRUD/status/roles/reset-password.
- BCrypt encoder bean is the shared encoder path; test source exercises password change, reload, login with new/old password, and session revocation.
- Refresh tokens are stored as token hashes; refresh rotation/reuse, inactive-account rejection, and access-session version invalidation have tests.
- Role/scope checks are split between Spring Security/method authorization and service-level scope checks.
- Audit service records selected authentication/security events; failed-login audit is separately tested.
- **Follow-up:** `AccountStatus.PENDING_VERIFICATION` exists, but no email/verification endpoint or flow was identified. Registration source should be reviewed against the intended activation policy.
- **Follow-up:** `LOCKED` status exists, but no in-app repeated-failure lockout or rate limiter was identified. Failed logins are audited; that is not itself brute-force throttling.
- **Follow-up:** logout accepts a required refresh-token body, but source behavior should be owner-confirmed for an unknown/invalid refresh token. The implementation path revokes account sessions even when the supplied token lookup finds no matching refresh-token row; confirm whether this is intentional account-wide logout semantics or should reject invalid tokens.

### Organization, Facility, and Department — implemented

- Public active discovery/detail and administrative create/update/status/deactivation operations are present.
- Query parsing is centralized, rejects repeated/invalid scalar parameters, bounds page size and filter lengths, escapes SQL-LIKE metacharacters, and adds a stable ID tie-breaker to discovery ordering.
- Parent activity is considered for public discovery reads.
- **Follow-up:** source service checks authorize parent scope but do not consistently reject creation under inactive parents. Confirm whether Facility creation under an inactive Organization and Department creation under an inactive Facility are allowed.
- **Follow-up:** Facility update checks both current and requested organization. The destination-scope check does not supply the current facility ID; as a result, a FACILITY ADMIN may be unable to update even its own facility. Confirm the intended permission and add an integration test for the expected behavior.
- **Follow-up:** status/deactivation cascade semantics (for example, deactivating an Organization while active descendants exist) need an explicit owner decision. Discovery hides inactive ancestry, but this audit found no cascade workflow.

### Patient Profile — implemented

- USER profile create/list/detail/update is owner-scoped; account ID is derived from principal, and update DTO excludes protected ownership/code/status fields.
- SYSTEM ADMIN list/detail/create/update/status endpoints are present.
- Patient code uniqueness and ownership/IDOR regression test source exist.
- Both list endpoints use Spring `Pageable`, not the strict Discovery/Admin User parser. Sort fields have no application-specific allowlist, and invalid property sorts may not map to the documented 400 behavior. Decide and test the public contract before treating arbitrary sorting as stable.
- Owner listing repository uses a fixed `createdAt` descending method order while controller/OpenAPI default declares ascending. Verify actual generated SQL/page ordering with H2 and align the contract to actual behavior; do not infer runtime ordering from documentation.
- No medical record, clinical encounter, appointment, or insurance/billing workflow is implemented in this module.

### Common, audit, health, and API documentation — partial/shared

- Shared response/error envelopes, validation handling, audit timestamps, correlation IDs, health/readiness, security error handling, and OpenAPI customization exist.
- Audit persistence is not a general audit search/export API.
- Custom readiness depends on datasource connectivity; liveness does not establish that the database is ready.
- No Actuator/metrics/tracing endpoint was identified.
- OpenAPI tests include source-level coverage for the 45-operation count, 13/32 security classification, response schemas, query parameters, and DELETE 204 content behavior. Runtime accessibility/static resource loading was not exercised in this audit.

### Service Catalog — design only

The Service Catalog contract and data model documents are present, but no production controller, DTO, service, repository, entity, migration, or test implementation was identified. Endpoints in those documents are proposals and are not part of the current 45 routes. Required product decisions include service-code uniqueness scope, organization/facility/department availability and inheritance, price ownership/overrides, currency, duration, inactive service behavior, and whether public discovery exposes price/details.

## 8. Error handling, validation, and response semantics

- Request-body validation is applied at controllers with `@Valid`; validation errors map to 400 through the common exception handling.
- Business validation and scope failures use explicit business/not-found/forbidden responses. Duplicate data is represented by 409 in the documented operations where applicable.
- Global errors use the common envelope; unexpected exceptions are handled as 500. Readiness is deliberately generic and hides database connection details.
- Security filter rejects malformed/invalid JWTs by clearing authentication; protected routes then return unauthorized through the security entry point.
- `DELETE /organizations/{id}`, `/facilities/{id}`, and `/departments/{id}` are soft-deactivate methods returning 204. OpenAPI source removes response content for 204.
- Contract docs contain endpoint descriptions and schema references but OpenAPI examples are limited/not established as a complete client-ready example set. Actual response shapes/statuses were not sampled at runtime here.

## 9. Automated test inventory and evidence

### Source inventory

There are **152 `@Test`/`@ParameterizedTest` annotations across 27 test files** in the inspected test source. Counts below are source counts, not executed tests or pass/fail/skip results.

| Group | Test files and source test count | Subtotal |
|---|---|---:|
| Health/common/OpenAPI/validation | `QueuecareBackendApplicationTests` 3; `OpenApiConfigurationTest` 4; `OpenApiRuntimeIntegrationTest` 2; `RequestValidationTest` 1; `MasterDataControllerTest` 3 | 13 |
| Identity/auth/admin/security | `ProductionJwtProfileIntegrationTest` 2; `FailedLoginAuditIntegrationTest` 1; `AdministrativeUserApiIntegrationTest` 12; `LastSystemAdminConcurrencyIntegrationTest` 1; `AdministrativeUserServiceSecurityTest` 15; `JwtServiceSecurityTest` 14; `RefreshTokenSecurityTest` 1; `SessionRevocationSecurityTest` 1; `BootstrapSystemAdminTest` 3; `SecurityExceptionHandlingTest` 9; `AdministrativeUserWriteApiIntegrationTest` 5; `AuthenticationPasswordPersistenceTest` 3; `AuthenticationApiIntegrationTest` 7; `AuthorizationServiceTest` 2 | 76 |
| Organization/Facility/Department | `DepartmentServiceTest` 11; `FacilityServiceTest` 7; `OrganizationServiceTest` 3 | 21 |
| Discovery/master-data integration | `DiscoveryRepositoryQueryTest` 5; `HospitalDiscoveryApiIntegrationTest` 13; `MasterDataWriteApiIntegrationTest` 6 | 24 |
| Patient Profile | `PatientProfileApiIntegrationTest` 17 | 17 |
| PostgreSQL persistence | `PostgreSqlPersistenceIntegrationTest` 1 | 1 |
| **Total source annotations** | **27 files** | **152** |

### Test environment and route coverage

- Fourteen `@SpringBootTest` classes declare explicit H2 datasource settings in source. The OpenAPI runtime test specifically sets a unique in-memory H2 URL, H2 driver, test-only credentials, `create-drop`, random port, and a datasource guard before its OpenAPI/Swagger HTTP requests.
- The PostgreSQL persistence test is conditional on a `DB_URL` environment property. Its source does not make the application's normal datasource configuration safe merely by setting that condition. Since the actual environment was not inspected and tests were not run, do not assume whether it would be skipped or what datasource it would select.
- Test source makes HTTP requests for all non-health business-route groups (auth, admin users, organization/facility/department, and patient profiles). The two health methods have direct controller tests, not an observed HTTP probe. This is source-level coverage mapping only; no test execution or assertion result is claimed.
- H2 test fixtures are synthetic test accounts/data. No production/admin account was used in this audit.
- **Execution result:** not run. No current PASS/FAIL/SKIP totals are available from this audit.

### Highest-value follow-up tests

1. Run isolated H2 route groups and OpenAPI runtime test only after confirming the tests' explicit H2 guards/configuration; then run the full Gradle suite only after the conditional PostgreSQL test's activation and datasource selection have been safely controlled.
2. Add HTTP health/readiness tests with a mocked or isolated datasource.
3. Add a facility-admin own-facility update test and inactive-parent create tests once the owner decisions are made.
4. Add patient sort tests for owner and admin listings, including invalid sort property, duplicate sorts, pagination boundaries, and effective direction.
5. Add auth policy tests for pending verification, failed-login throttling/lockout, and logout with an unknown refresh token after product decisions.
6. Add OpenAPI runtime assertions for public PII fields and the resolved patient ordering contract.
7. Service Catalog tests must wait for approved domain/scope/pricing decisions and implementation.

## 10. PostgreSQL, deployment, and production readiness

| Area | Audit evidence | Status |
|---|---|---|
| Normal datasource | `application.properties` uses PostgreSQL URL/driver; actual connection was not attempted | Static config identified; no DB access |
| Schema management | `spring.jpa.hibernate.ddl-auto=update`; no migration tool/dependency or SQL migration file identified | Production blocker/follow-up: approve versioned migration and schema ownership strategy |
| PostgreSQL integration | One opt-in persistence test; condition is `DB_URL`-based; actual env was not checked | Not verified; do not run without an isolated, explicit database target |
| H2 isolation | Test-only H2 dependency; integration test classes generally specify H2; OpenAPI runtime test has explicit guard | Source present; tests not run |
| Credentials/secrets | Secret values/environment variables not inspected | Not verified by design |
| JWT startup | `JwtService` requires a configured signing secret of at least 32 characters | Startup not attempted; no real secret accessed |
| Bootstrap admin | Bootstrap component exists; runtime condition/config values not inspected | Not verified |
| TLS/CORS/rate limiting | No deployment configuration inspected; no app-level rate limiter identified | Deployment controls not verified; security owner follow-up |
| OpenAPI runtime | H2 random-port integration test source exists | No HTTP request made in this audit |
| Swagger UI rendering | HTTP/static resource test source exists; no browser used | Browser rendering not verified |
| Data migration/backup/restore | Not tested; no database read/write performed | Not verified |

**Safe verification path:** first review and correct the PostgreSQL test's explicit datasource selection/activation contract; establish an approved isolated PostgreSQL test instance for PostgreSQL-specific verification; use the existing guarded H2 test for OpenAPI; separately verify migration scripts and restore/rollback procedures. Do not use the normal `bootRun` configuration for isolated OpenAPI verification.

## 11. Postman readiness (metadata-only)

Three Postman collections were identified: Identity/RBAC, Foundation/MasterData, and Patient Profile. No Service Catalog collection was identified. The collection request method/URL metadata was inspected; environment values, tokens, credentials, request bodies, and response examples were not inspected. No Postman request was executed.

| Readiness criterion | Finding |
|---|---|
| Collection presence | Three domain collections exist; Service Catalog collection absent |
| Endpoint alignment | Collection request paths/methods are present for current domains; completeness was not proven by running or comparing every request assertion |
| Base URL | Collections use environment-driven URL metadata; actual environment value was not read and target host is unknown |
| Authentication | Identity collection is named for auth/RBAC workflows; actual credentials/token variable values were not inspected |
| Synthetic test users | Project docs describe synthetic fixtures, but active environment/test account configuration was not inspected |
| Safe target database | No Postman database isolation can be proven from metadata alone |
| Mutating requests | Identity/admin/master-data collections include workflows that can create/update/deactivate data; they must not be run against production or an unverified environment |
| Service Catalog | No collection or live endpoint exists in source |
| Execution status | Not run |
| Overall | **Not ready for an end-to-end Postman sign-off** until environment URL, isolated database, synthetic accounts, expected data, and cleanup policy are reviewed without exposing secrets |

## 12. Documentation consistency

- [README.md](../README.md) contains feature sections for Doctor/Medical Service, appointments, payments, check-in/encounter, queue, diagnostics, notifications, and dashboards. Those should be clearly labeled as proposed/future where no corresponding production source exists.
- The README's backend topology/feature narrative should be reconciled with the actual current modules listed in Section 3.
- The repository has an Administrative User API contract and Hospital Discovery API documentation, but no single human-authored contract document covering all 45 current operations was identified. OpenAPI source exists but runtime output is not verified in this audit.
- [QUEUECARE_PROJECT_AUDIT.md](QUEUECARE_PROJECT_AUDIT.md) records earlier dated findings and test snapshots. Treat its historical totals/status as snapshots; current source now contains 152 test annotations and this audit did not execute them.
- [QUEUECARE_SERVICE_CATALOG_API_CONTRACT.md](QUEUECARE_SERVICE_CATALOG_API_CONTRACT.md) and [QUEUECARE_SERVICE_CATALOG_DATA_MODEL.md](QUEUECARE_SERVICE_CATALOG_DATA_MODEL.md) are proposals; they must not be represented as implemented API/schema.

## 13. Owner decisions and blockers

Decisions to close before dependent implementation or production approval:

1. **Database change control:** replace or explicitly govern `ddl-auto=update`; choose migration tool/ownership/rollback process, and require an isolated PostgreSQL test target.
2. **PostgreSQL test safety:** define a dedicated datasource property and activation guard so the opt-in test cannot accidentally use the normal application datasource.
3. **Public privacy:** approve or remove Organization/Facility email and phone from anonymous discovery responses.
4. **Facility scope:** may FACILITY ADMIN update its own facility? Resolve the observed service-level scope behavior and test it.
5. **Inactive parents:** may a facility be created under an inactive organization or a department under an inactive facility? Define reactivation/cascade semantics.
6. **Status cascades:** define whether Organization/Facility deactivation cascades to children or merely hides descendants from public discovery.
7. **Logout invalid token:** decide whether unknown refresh-token logout should be rejected or intentionally revoke all sessions for that authenticated account.
8. **Patient sorting:** resolve fixed `createdAt` descending repository ordering versus OpenAPI's ascending default; decide supported sort fields and invalid sort response.
9. **Account lifecycle:** decide whether public registration is immediately active or must use an email-verification flow; define how `PENDING_VERIFICATION` is entered/cleared.
10. **Brute-force protection:** approve rate limiting and/or lockout thresholds and storage strategy; `LOCKED` status alone is not a lockout mechanism.
11. **Service Catalog:** approve code uniqueness scope, availability inheritance, pricing/currency ownership, duration, department mapping, public visibility, and history/price snapshot policy.
12. **Deployment security:** provide separate evidence for TLS termination, CORS allowlist, edge rate limiting, secret management, network policy, backups, and monitoring.

## 14. Recommended phased completion roadmap

| Priority/phase | Scope and dependencies | Deliverables and acceptance gates |
|---|---|---|
| P0 — Release safety | Precedes production data and all runtime sign-off | Decide schema migration/ownership; correct PostgreSQL test datasource selection; verify backups/restore; externalize JWT/database secrets; capture deployment TLS/CORS/rate-limit evidence; approve public PII and pending auth decisions |
| P1 — Current API contract closure | Current 45 routes; independent of new workflow modules | Run guarded H2 OpenAPI + focused API tests; align patient pagination/sorting docs and actual behavior; test health/readiness over HTTP; resolve facility scope and inactive-parent behavior; make README implemented-vs-planned status explicit |
| P2 — Service Catalog implementation | Depends on approved Service Catalog domain/API/data decisions; no appointment implementation yet | Category/service DTOs, entities, repositories, services, controllers, authorization/scope, status/audit, validation, uniqueness, H2 tests, OpenAPI, integration tests; do not add unapproved pricing/inheritance behavior |
| P3 — Doctor/staff and department association | Depends on Organization/Facility/Department and owner-approved role/scope model | Provider profile, service/department association, status, scoped admin CRUD, user-facing safe fields, tests and API docs |
| P4 — Schedule and capacity | Depends on Doctor/staff, facility/department, and Service Catalog availability | Availability rules, slot/capacity persistence, time-zone policy, concurrency/overbooking protection, test strategy for database locking |
| P5 — Appointment/booking | Depends on patient identity/profile, service catalog, provider schedule | Search availability, create/reschedule/cancel, idempotency, ownership, state transitions, price snapshot, authorization and concurrency tests |
| P6 — Check-in, encounter, and queue | Depends on appointment/check-in policy and patient/provider identity | Check-in, encounter lifecycle, queue ticket/order/status, idempotent transitions, audit and operational visibility |
| P7 — Clinical orders and diagnostics | Depends on encounter and Service Catalog | Encounter-linked service orders, diagnostic results/status, sensitive-data authorization and audit; no clinical data exposure through public discovery |
| P8 — Payments | Depends on booking, approved price snapshot, payment-provider decision | Payment intent/status, idempotency, provider integration, reconciliation/refund/security tests; do not treat appointment creation as payment confirmation |
| P9 — Notifications and reporting | Depends on stable lifecycle events/data ownership | Notification preferences/delivery/retry policy, audit-safe templates, operational reports and privacy review |
| P10 — End-to-end release gate | Depends on all approved modules and isolated environments | Run full tests with safe PostgreSQL selection, API contract checks, Postman collections against synthetic isolated data, security/privacy checks, migration rehearsal, backup/restore and deployment observability |

The roadmap is dependency-ordered and does not create or imply approval for Appointment, Queue, or Clinical Workflow implementation.

## 15. Final audit outcome

- **Current API source inventory:** 45 mappings across nine controllers.
- **Static OpenAPI declaration:** 45 operations; 13 public and 32 protected.
- **Test source inventory:** 152 test annotations in 27 files; **no tests executed** and no pass/fail/skip totals asserted.
- **Runtime/API verification:** not performed.
- **PostgreSQL/database:** not accessed.
- **Postman:** metadata-only inspection; no environment values read and no request executed.
- **Files modified for this audit:** this report only. Existing worktree changes from earlier phases were preserved.
- **Commit/push:** none.
- **Verdict:** **ACCEPT WITH FOLLOW-UP** — useful implementation and test scaffolding are present, but production readiness and several domain/security decisions remain unverified or unresolved.


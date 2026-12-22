# QUEUECARE — Phase 1 Existing API Completion Plan

**Ngay lap:** 2026-12-22
**Phuong phap:** Read-only source/document/Postman metadata audit
**Nguon su that:** `docs/QUEUECARE_API_MASTER_CHECKLIST.md`
**Pham vi:** QC-API-001 through QC-API-045 only

Phase nay khong implement, khong sua tai lieu/source, khong chay build/test/app/Postman/HTTP, khong ket noi database va khong truy xuat secret.

## 1. Executive Summary

Co 45 HTTP operations da duoc mapping trong source; master checklist xac nhan 45 operations tren 9 controller. Khong thay change current endpoint path trong pham vi nay.

Plan Phase 1 gom:

- **FIX findings:** 4
- **ADD findings:** 3
- **VERIFY work items:** 12
- **OWNER decisions:** 13
- Severity được recalculated từ mọi FIX/ADD/VERIFY item: P0 2, P1 14, P2 3, P3 0.
- Findings da xac nhan: PostgreSQL test datasource isolation, Facility Admin target-scope call, patient source-level ordering inconsistency va validation/error message inconsistency.
- Public PII, inactive hierarchy lifecycle, patient scope/cardinality, logout semantics, status/deactivate semantics va schema release policy la OWNER decisions hoặc policy gaps, khong duoc goi la confirmed defect cho den khi owner contract xac dinh.
- No endpoint duplication is proposed. Status/deactivate overlap remains an owner-contract question, not a reason to create/remove endpoints.

Final verdict: **PLAN COMPLETE — IMPLEMENTATION BLOCKED PENDING OWNER APPROVAL AND PHASE 1 BATCH ACCEPTANCE**.

## 2. Scope and Audit Method

Da inspect:

- 9 REST controllers va 45 mapping.
- Authentication, admin RBAC, organization/facility/department, patient va health source.
- DTO, entity, repository, service, security, exception va OpenAPI source.
- Test source files va Postman collection request metadata.
- Master checklist va existing design documents.

Khong inspect secret values va khong tao du lieu database. Khong thay doi source/config/test/Postman/Markdown khac.

## 3. Current 45-API Inventory Reconciliation

| QC range | Module | Count | Existing source confirmation | Phase 1 action |
|---|---|---:|---|---|
| QC-API-001–002 | Health & System | 2 | Health/readiness controller | P0 isolation, response, runtime verify |
| QC-API-003–009 | Authentication & Identity | 7 | AuthController + AuthenticationService | Session, refresh/logout, registration policy verify |
| QC-API-010–016 | Admin User & RBAC | 7 | AdminUserController + AdministrativeUserService | Scope, role/status, pagination verify |
| QC-API-017–022 | Organization | 6 | OrganizationController + service/repository | Lifecycle/PII/status/duplicate verify |
| QC-API-023–029 | Facility | 7 | FacilityController + service/repository | Scope bug, lifecycle, PII verify |
| QC-API-030–036 | Department/Discovery | 7 | DepartmentController + nested controller | Parent lifecycle, cross-parent update verify |
| QC-API-037–045 | Patient | 9 | Patient/Admin controllers + service/repository | IDOR, sorting, PII, scope verify |

Individual API accountabilities:

| API IDs | Confirmed static purpose | Required Phase 1 work |
|---|---|---|
| 001–002 | Liveness/readiness | Verify datasource envelope and runtime DB result |
| 003–005 | Register/login/refresh | Verify lifecycle, JWT/refresh behavior, owner decisions |
| 006–009 | Logout/me/change-password/update profile | Owner logout contract, session invalidation, privacy |
| 010–016 | Admin list/detail/create/update/status/roles/reset | Scope regression, pagination, last-admin, validation |
| 017–019 | Organization create/list/detail | Public DTO/privacy, duplicate, active-only read |
| 020–022 | Organization update/status/deactivate | Parent lifecycle, overlap semantics, cascade decision |
| 023–026 | Facility create/list/detail/nested list | Public PII, parent active state, scope |
| 027–029 | Facility update/status/deactivate | Fix P1 FACILITY ADMIN bug, lifecycle, overlap |
| 030–032 | Department create/list/detail | Parent lifecycle, public PII not high |
| 033–036 | Department update/status/deactivate/nested list | Cross-facility scope, parent lifecycle, overlap |
| 037–040 | Patient owner create/list/detail/update | Ownership/IDOR, sorting, PII |
| 041–045 | Patient admin list/detail/create/update/status | SYSTEM-only scope, sorting, owner decision |

All 45 IDs are therefore individually covered. Service Catalog IDs 046–063 remain outside implementation scope.

### Complete 45-row API traceability

| QC-API ID | Method and exact path | Controller and method | Related findings/owners | Implementation batch | Current evidence status |
|---|---|---|---|---|---|
| QC-API-001 | GET `/api/v1/health` | `common/health/HealthController.health()` | P1-VERIFY-010; P1-OWNER-010 | Batch 7; Batch 8 verify | EXISTING source; NOT VERIFIED runtime |
| QC-API-002 | GET `/api/v1/health/readiness` | `common/health/HealthController.readiness()` | P1-FIX-001; P1-ADD-001; P1-VERIFY-001/012; P1-OWNER-012 | Batch 1; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-003 | POST `/api/v1/auth/register` | `identity/controller/AuthController.register()` | P1-VERIFY-002/010; P1-OWNER-009/010 | Batch 4; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-004 | POST `/api/v1/auth/login` | `identity/controller/AuthController.login()` | P1-VERIFY-002/010; P1-OWNER-009/010 | Batch 4; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-005 | POST `/api/v1/auth/refresh` | `identity/controller/AuthController.refresh()` | P1-VERIFY-003/010; P1-OWNER-009/010 | Batch 4; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-006 | POST `/api/v1/auth/logout` | `identity/controller/AuthController.logout()` | P1-VERIFY-004/010; P1-OWNER-002/010 | Batch 4; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-007 | GET `/api/v1/auth/me` | `identity/controller/AuthController.me()` | P1-VERIFY-005/010; P1-OWNER-010 | Batch 4; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-008 | PATCH `/api/v1/auth/change-password` | `identity/controller/AuthController.changePassword()` | P1-VERIFY-004/010; P1-OWNER-010 | Batch 4; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-009 | PATCH `/api/v1/auth/me` | `identity/controller/AuthController.updateProfile()` | P1-VERIFY-005/010; P1-OWNER-010 | Batch 4; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-010 | GET `/api/v1/admin/users` | `identity/controller/AdminUserController.findAll()` | P1-ADD-002; P1-VERIFY-006/010; P1-OWNER-010 | Batch 2 scope; Batch 7 validation; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-011 | GET `/api/v1/admin/users/{id}` | `identity/controller/AdminUserController.findById()` | P1-ADD-002; P1-VERIFY-006/010; P1-OWNER-010 | Batch 2 scope; Batch 7 validation; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-012 | POST `/api/v1/admin/users` | `identity/controller/AdminUserController.create()` | P1-ADD-002; P1-VERIFY-006/010; P1-OWNER-010 | Batch 2 scope; Batch 7 validation; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-013 | PATCH `/api/v1/admin/users/{id}` | `identity/controller/AdminUserController.update()` | P1-ADD-002; P1-VERIFY-006/010; P1-OWNER-010 | Batch 2 scope; Batch 7 validation; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-014 | PATCH `/api/v1/admin/users/{id}/status` | `identity/controller/AdminUserController.updateStatus()` | P1-ADD-002; P1-VERIFY-006/010; P1-OWNER-010 | Batch 2 scope; Batch 7 validation; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-015 | PATCH `/api/v1/admin/users/{id}/roles` | `identity/controller/AdminUserController.updateRoles()` | P1-ADD-002; P1-VERIFY-006/010; P1-OWNER-010 | Batch 2 scope; Batch 7 validation; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-016 | POST `/api/v1/admin/users/{id}/reset-password` | `identity/controller/AdminUserController.resetPassword()` | P1-ADD-002; P1-VERIFY-006/010; P1-OWNER-010 | Batch 2 scope; Batch 7 validation; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-017 | POST `/api/v1/organizations` | `organization/controller/OrganizationController.create()` | P1-ADD-003; P1-VERIFY-007/010; P1-OWNER-003/004/011/012 | Batch 3; Batch 1 guard; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-018 | GET `/api/v1/organizations` | `organization/controller/OrganizationController.findAll()` | P1-VERIFY-008/010; P1-OWNER-005/010 | Batch 6; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-019 | GET `/api/v1/organizations/{id}` | `organization/controller/OrganizationController.findById()` | P1-VERIFY-008/010; P1-OWNER-005/010 | Batch 6; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-020 | PUT `/api/v1/organizations/{id}` | `organization/controller/OrganizationController.update()` | P1-ADD-003; P1-VERIFY-007/010; P1-OWNER-003/004/010/011 | Batch 3; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-021 | PATCH `/api/v1/organizations/{id}/status` | `organization/controller/OrganizationController.updateStatus()` | P1-VERIFY-007/010; P1-OWNER-003/004/010 | Batch 3; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-022 | DELETE `/api/v1/organizations/{id}` | `organization/controller/OrganizationController.deactivate()` | P1-VERIFY-007/010; P1-OWNER-003/004/010 | Batch 3; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-023 | POST `/api/v1/facilities` | `facility/controller/FacilityController.create()` | P1-ADD-003; P1-VERIFY-007/010; P1-OWNER-003/011/012 | Batch 3; Batch 1 guard; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-024 | GET `/api/v1/facilities` | `facility/controller/FacilityController.findAll()` | P1-VERIFY-008/010; P1-OWNER-005/010 | Batch 6; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-025 | GET `/api/v1/facilities/{id}` | `facility/controller/FacilityController.findById()` | P1-VERIFY-008/010; P1-OWNER-005/010 | Batch 6; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-026 | GET `/api/v1/organizations/{organizationId}/facilities` | `facility/controller/FacilityController.findByOrganization()` | P1-VERIFY-008/010; P1-OWNER-005/010 | Batch 6; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-027 | PUT `/api/v1/facilities/{id}` | `facility/controller/FacilityController.update()` | P1-FIX-002; P1-VERIFY-007/010; P1-OWNER-001/010 | Batch 2; Batch 7; Batch 8 | EXISTING source; direct scope mismatch; NOT VERIFIED runtime |
| QC-API-028 | PATCH `/api/v1/facilities/{id}/status` | `facility/controller/FacilityController.updateStatus()` | P1-VERIFY-007/010; P1-OWNER-003/004/010 | Batch 3; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-029 | DELETE `/api/v1/facilities/{id}` | `facility/controller/FacilityController.deactivate()` | P1-VERIFY-007/010; P1-OWNER-003/004/010 | Batch 3; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-030 | POST `/api/v1/departments` | `department/controller/DepartmentController.create()` | P1-ADD-003; P1-VERIFY-007/010; P1-OWNER-003/011/012 | Batch 3; Batch 1 guard; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-031 | GET `/api/v1/departments` | `department/controller/DepartmentController.findAll()` | P1-VERIFY-008/010; P1-OWNER-010 | Batch 6; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-032 | GET `/api/v1/departments/{id}` | `department/controller/DepartmentController.findById()` | P1-VERIFY-008/010; P1-OWNER-010 | Batch 6; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-033 | PUT `/api/v1/departments/{id}` | `department/controller/DepartmentController.update()` | P1-ADD-003; P1-VERIFY-007/010; P1-OWNER-003/010/011 | Batch 3; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-034 | PATCH `/api/v1/departments/{id}/status` | `department/controller/DepartmentController.updateStatus()` | P1-VERIFY-007/010; P1-OWNER-003/004/010 | Batch 3; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-035 | DELETE `/api/v1/departments/{id}` | `department/controller/DepartmentController.deactivate()` | P1-VERIFY-007/010; P1-OWNER-003/004/010 | Batch 3; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-036 | GET `/api/v1/facilities/{facilityId}/departments` | `department/controller/FacilityDepartmentController.findByFacility()` | P1-VERIFY-008/010; P1-OWNER-010 | Batch 6; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-037 | POST `/api/v1/patients` | `patient/controller/PatientProfileController.create()` | P1-VERIFY-009/010; P1-OWNER-007/010 | Batch 5; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-038 | GET `/api/v1/patients` | `patient/controller/PatientProfileController.findAll()` | P1-FIX-003; P1-VERIFY-009/010; P1-OWNER-006/007/010 | Batch 5; Batch 7; Batch 8 | EXISTING source; source ordering declarations differ; effective runtime ordering NOT VERIFIED |
| QC-API-039 | GET `/api/v1/patients/{id}` | `patient/controller/PatientProfileController.findById()` | P1-VERIFY-009/010; P1-OWNER-007/008/010 | Batch 5; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-040 | PATCH `/api/v1/patients/{id}` | `patient/controller/PatientProfileController.update()` | P1-VERIFY-009/010; P1-OWNER-007/008/010 | Batch 5; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-041 | GET `/api/v1/admin/patients` | `patient/controller/AdminPatientProfileController.findAll()` | P1-VERIFY-009/010; P1-OWNER-006/008/010 | Batch 5 owner; Batch 2 cross-module RBAC dependency review only; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-042 | GET `/api/v1/admin/patients/{id}` | `patient/controller/AdminPatientProfileController.findById()` | P1-VERIFY-009/010; P1-OWNER-008/010 | Batch 5 owner; Batch 2 cross-module RBAC dependency review only; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-043 | POST `/api/v1/admin/patients` | `patient/controller/AdminPatientProfileController.create()` | P1-VERIFY-009/010; P1-OWNER-008/010 | Batch 5 owner; Batch 2 cross-module RBAC dependency review only; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-044 | PATCH `/api/v1/admin/patients/{id}` | `patient/controller/AdminPatientProfileController.update()` | P1-VERIFY-009/010; P1-OWNER-008/010 | Batch 5 owner; Batch 2 cross-module RBAC dependency review only; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |
| QC-API-045 | PATCH `/api/v1/admin/patients/{id}/status` | `patient/controller/AdminPatientProfileController.changeStatus()` | P1-VERIFY-009/010; P1-OWNER-008/010 | Batch 5 owner; Batch 2 cross-module RBAC dependency review only; Batch 7; Batch 8 | EXISTING source; NOT VERIFIED runtime |

## 4. FIX Findings

### P1-FIX-001

- **Related QC-API:** 002, 023–036
- **Priority:** P0
- **Category:** FIX
- **Evidence:** `src/test/java/org/example/queuecarebackend/integration/PostgreSqlPersistenceIntegrationTest.java`, class uses `@EnabledIfEnvironmentVariable(named="DB_URL", matches="jdbc:postgresql:.+")`; no `@DynamicPropertySource` or datasource override. `src/main/resources/application.properties` has fixed PostgreSQL URL and `ddl-auto=update`.
- **Current behavior:** `DB_URL` only enables/skips the JUnit test; it does not configure Spring datasource.
- **Expected behavior:** A PostgreSQL test must use an explicitly approved isolated datasource and reject forbidden/unknown databases before context startup.
- **Impact:** Test could write or mutate a local/default/non-approved PostgreSQL database.
- **Root cause:** Conditional activation is not connected to Spring property binding.
- **Proposed change:** Add test profile/property binding and a pre-context datasource guard; require explicit test identity and create-drop/approved migration policy; never allow production profile.
- **Regression test required:** Test class/failure guard verifies PostgreSQL URL, driver, profile, schema policy and local/production hostname rejection.
- **Runtime verification required:** Run in isolated PostgreSQL only after owner approval.
- **Dependencies:** Environment/test profile decision.
- **OWNER approval required:** YES
- **Confidence:** CONFIRMED

### P1-FIX-002

- **Related QC-API:** 027
- **Priority:** P1
- **Category:** FIX
- **Evidence:** `FacilityService.update()` calls `ensureScope(facility.organizationId, facilityId)` then `ensureScope(targetOrganizationId, null)`; `AuthorizationService.ensureFacilityScope()` requires non-null matching facilityId for FACILITY scope.
- **Current behavior:** The source passes `null` as `facilityId` during the target-Organization scope check. This is a confirmed direct call-chain behavior. In FACILITY scope, `ensureFacilityScope()` then cannot match the assigned facility and can reject the request.
- **Contract violation:** NOT CONFIRMED until owner approves the policy that an assigned FACILITY ADMIN may update that Facility and/or move it between Organizations.
- **Impact:** Core assigned-facility update denied or inconsistent cross-parent behavior.
- **Root cause:** Scope call passes `null` facilityId for target Organization.
- **Proposed change:** After owner decision, evaluate current and target scopes using existing Facility/Organization IDs in one explicit policy helper.
- **Regression test required:** HTTP H2 test for allowed assigned Facility update and denied Facility/Organization moves.
- **Runtime verification required:** H2 integration + isolated PostgreSQL if policy involves persistence.
- **Dependencies:** P1-OWNER-001.
- **OWNER approval required:** YES
- **Confidence:** CONFIRMED

### P1-FIX-003

- **Related QC-API:** 038
- **Priority:** P1
- **Category:** FIX
- **Evidence:** `PatientProfileController.findAll()` declares `@PageableDefault(size=20, sort="createdAt")`, while `PatientProfileService.findAllForCurrentUser()` calls repository method `findAllByAccount_IdOrderByCreatedAtDesc`.
- **Current behavior:** The repository method name statically declares `createdAt DESC`; the controller declares a Pageable default containing `createdAt`, without an explicit direction. Effective ordering and the interaction with client-supplied Pageable sorting are not proven at runtime.
- **Contract violation:** NOT CONFIRMED. The source-level declaration mismatch requires focused repository and HTTP integration tests before it can be called a runtime defect or an owner-approved contract violation.
- **Impact:** If the repository query overrides Pageable sorting as source structure suggests, returned patient order may conflict with client sort parameters or documentation; this remains an evidence gap until tested.
- **Root cause:** Potential split between a method-derived static `DESC` query and a generic Pageable contract. A database/repository test is needed to confirm which ordering is effective.
- **Proposed change:** Centralize and explicitly test patient sort validation and repository ordering after the owner-approved default/allowlist is chosen.
- **Regression test required:** Repository tests for default and explicit order; HTTP tests for default, ASC/DESC, invalid sort, duplicate sort and page/size boundaries.
- **Runtime verification required:** Yes.
- **Dependencies:** P1-OWNER-006.
- **OWNER approval required:** YES
- **Confidence:** CONFIRMED SOURCE INCONSISTENCY; RUNTIME DEFECT NOT CONFIRMED

### P1-FIX-004

- **Related QC-API:** 003–016, 017–036, 037–045
- **Priority:** P1
- **Category:** FIX
- **Evidence:** Several admin DTOs use no custom messages; discovery and administrative query support use English/mixed text; master/patient DTOs use Vietnamese.
- **Current behavior:** Validation/error contract language and field behavior vary.
- **Expected behavior:** One approved language, envelope and field-error behavior.
- **Impact:** Postman/UI assertions and API consumer contract are unstable.
- **Root cause:** No centralized contract for default Bean Validation messages and query exceptions.
- **Proposed change:** Standardize error factory/messages and add explicit annotations across existing DTOs.
- **Regression test required:** All 10 error groups in Foundation section G.
- **Runtime verification required:** Yes.
- **Dependencies:** P1-OWNER-010.
- **OWNER approval required:** YES
- **Confidence:** CONFIRMED

This pass reclassifies schema management and unresolved policy separately:

- **P1-FIX-005 removed:** `spring.jpa.hibernate.ddl-auto=update` and absence of Flyway/Liquibase are confirmed source facts, but they do not prove a defect in the behavior of any existing QC-API. This is now P1-OWNER-011 as a schema/release policy gap.
- No migration startup, rollback or PostgreSQL compatibility test is required as an existing-API regression until an owner-approved migration policy exists.
- FACILITY target policy remains P1-FIX-002 only for the direct null-facilityId call-chain mismatch; the approved target-move behavior remains P1-OWNER-001.
- Public PII, inactive parent policy, SYSTEM-only patient admin, status/deactivate overlap and logout semantics remain OWNER decisions or policy gaps.
- Password verification/recovery and audit/report scope are outside the confirmed existing 45-API contract.


## 5. ADD Findings

### P1-ADD-001

- **Related QC-API:** 002
- **Priority:** P2
- **Category:** ADD
- **Evidence:** Readiness source checks datasource and declares success/503 response shapes, but no repository change or runtime response is evidenced by this plan.
- **Current behavior:** This is a documentation/source-contract improvement: the generic response shape and 503 contract should be explicitly stabilized in OpenAPI.
- **Expected behavior:** A future stable readiness success/error contract with no secret data.
- **Impact:** Monitoring and Postman contracts may depend on a clear runtime shape; no runtime response defect is proven by static source.
- **Proposed change:** Add/confirm OpenAPI 200/503 and explicit response schema as a documentation/API-contract task.
- **Regression test required:** DB UP/DOWN, no credential leak.
- **Runtime verification required:** Yes.
- **OWNER approval required:** NO
- **Confidence:** CONFIRMED DOCUMENTATION/CONTRACT GAP; RUNTIME DEFECT NOT CONFIRMED

### P1-ADD-002

- **Related QC-API:** 010–016
- **Priority:** P1
- **Category:** ADD
- **Evidence:** Admin User pagination allowlist exists; role/status validation DTOs are source fields.
- **Current behavior:** Core scope behavior is present, but no complete contract for every invalid enum/missing field is source-documented.
- **Expected behavior:** Complete 400/401/403/404/409 response and field validation matrix.
- **Proposed change:** Add explicit DTO messages and OpenAPI examples.
- **Regression test required:** invalid role/status/scope, last admin, password and page/sort.
- **Runtime verification required:** Yes.
- **OWNER approval required:** NO
- **Confidence:** CONFIRMED

### P1-ADD-003

- **Related QC-API:** 023–036
- **Priority:** P1
- **Category:** ADD
- **Evidence:** Unique constraints and duplicate checks exist, but no explicit transaction/race test in every master-data write.
- **Current behavior:** Pre-check then insert; database constraint can map to 409.
- **Evidence gap:** Missing explicit master-data transaction/concurrency tests does not prove that a race condition occurs. It means concurrent duplicate behavior has not been demonstrated.
- **Expected behavior:** Duplicate/race behavior should be testable if PostgreSQL concurrency is in scope.
- **Proposed change:** Standardize conflict mapping and add concurrent duplicate tests if PostgreSQL isolation is available.
- **Regression test required:** Duplicate sequential/concurrent and cross-parent name.
- **Runtime verification required:** Yes.
- **OWNER approval required:** NO
- **Confidence:** CONFIRMED SOURCE GAP / RACE CONDITION NOT PROVEN

## 6. VERIFY Work Items

| Finding ID | Work item | Related APIs | Priority | Verification |
|---|---|---|---|---|
| P1-VERIFY-001 | Verify liveness and readiness against isolated datasource | 001–002 | P0 | Runtime H2/PostgreSQL |
| P1-VERIFY-002 | Verify register/login/password hash/status behavior | 003–004 | P1 | HTTP integration |
| P1-VERIFY-003 | Verify refresh rotation/replay/expiry/retoken revocation | 005 | P1 | HTTP integration |
| P1-VERIFY-004 | Verify logout/change-password session invalidation | 006, 008 | P1 | HTTP integration |
| P1-VERIFY-005 | Verify `/me` profile and PII response | 007, 009 | P1 | HTTP integration |
| P1-VERIFY-006 | Verify admin user scope/pagination/last-admin | 010–016 | P1 | HTTP + isolation |
| P1-VERIFY-007 | Verify organization/facility/department active and inactive hierarchy | 017–036 | P1 | H2/PostgreSQL integration |
| P1-VERIFY-008 | Verify public discovery PII, filters and pagination | 018–019, 024–026, 031–032, 036 | P1 | Anonymous HTTP |
| P1-VERIFY-009 | Verify owner and admin patient IDOR/privacy/sort | 037–045 | P1 | HTTP integration |
| P1-VERIFY-010 | Verify all validation/envelope/exception edge cases | 001–045 | P1 | HTTP integration |
| P1-VERIFY-011 | Inspect Postman collection metadata and prepare a future assertion checklist | 001–045 | P2 | Metadata read-only only; actual Postman/Newman deferred |
| P1-VERIFY-012 | Verify a running application's OpenAPI document | 001–045 | P2 | Runtime verification after app startup and environment approval |

Each work item remains NOT VERIFIED because this phase did not run code/tests.

## 7. OWNER Decision Register

| ID | Decision | APIs | Finding |
|---|---|---|---|
| P1-OWNER-001 | May FACILITY ADMIN update assigned Facility and move Facility between Organizations? | 027 | P1-FIX-002 |
| P1-OWNER-002 | Preserve account-wide logout revocation or change to supplied-session-only logout | 006 | Source behavior is account-wide; owner decision is policy |
| P1-OWNER-003 | Create under inactive parent; parent deactivate cascade; reactivation descendant behavior | 023–036 | Source behavior; policy unresolved |
| P1-OWNER-004 | Canonical status/deactivate semantics for Organization/Facility/Department | 021–022, 028–029, 034–035 | Overlap observed; policy unresolved |
| P1-OWNER-005 | Public Organization/Facility fields including email/phone/address/status/IDs/timestamps | 018–019, 024–026 | Confirmed exposure; field policy unresolved |
| P1-OWNER-006 | Patient default sort ASC/DESC and allowlist | 038, 041 | Confirmed mismatch; approved contract unresolved |
| P1-OWNER-007 | Patient dependent/guardian model and account cardinality | 037–045 | Future patient policy |
| P1-OWNER-008 | Organization/facility admin patient scope | 041–045 | Confirmed SYSTEM-only implementation; scope policy unresolved |
| P1-OWNER-009 | Registration verification, password recovery and login lifecycle policy | 003–005 | No new endpoint approved |
| P1-OWNER-010 | Approved validation/error language and response status semantics | 001–045 | Confirmed inconsistency plus contract choice |
| P1-OWNER-011 | Production/staging migration/release policy; whether Flyway/Liquibase is required | 017–045 and future PostgreSQL execution | Confirmed `ddl-auto=update` and no migration tooling; no existing-API defect confirmed |
| P1-OWNER-012 | Dedicated PostgreSQL test database/schema and execution approval | 002, 017–045 | Required before PostgreSQL integration |
| P1-OWNER-013 | Audit retention/export/query permissions | Future Audit & Reporting scope; no direct QC-API-001–045 implementation dependency identified | Future reporting/audit scope |

### P1-OWNER-002 source evidence

- **Input:** `AuthController.logout()` accepts `TokenRequest` containing `refreshToken` through `POST /api/v1/auth/logout`.
- **Exact source:** `identity/controller/AuthController.logout()` calls `AuthenticationService.logout(TokenRequest)`.
- **Refresh-token behavior:** `AuthenticationService.logout()` hashes the supplied refresh token and calls `findByTokenHash(hash).ifPresent(RefreshToken::revoke)`. It then calls `RefreshTokenRepository.revokeAllForAccount(account)`, whose query revokes every unrevoked refresh token for that account.
- **Access-JWT behavior:** After logout, `SessionRevocationService.revokeAccountSessions(accountId)` increments `Account.sessionVersion`. `JwtAuthenticationFilter` compares the JWT `sessionVersion` claim with the current account `sessionVersion`; a pre-logout JWT is not accepted on subsequent protected requests. This is static source evidence; the exact runtime timing at token validation is consistent with the filter and not dependent on endpoint execution.
- **Unknown/unmatched supplied refresh token:** Source still revokes all refresh tokens and increments the account session version because the all-account revocation calls are unconditional after the lookup.
- **NOT DETERMINABLE FROM STATIC SOURCE:** Whether external infrastructure, proxy behavior or deployment configuration revokes a still-cached JWT before the next HTTP request, and no runtime/Postman result is claimed.
- **Owner decision:** Preserve this current account-wide logout behavior or change the implementation to supplied-session-only logout. Runtime behavior remains NOT VERIFIED.

## 8. Security and RBAC Review

- `SecurityConfig` permits public GET Organization/Facility/Department/health and public auth register/login/refresh.
- JWT filter and method security are present.
- Admin user scope is source implemented by SYSTEM/ORGANIZATION/FACILITY checks.
- Admin patient service is SYSTEM-only.
- Patient owner list/detail/update use account ID relation.
- No role beyond USER/ADMIN is implemented.
- Scope escalation risk remains:
  - QC-API-027 target-scope bug.
  - Cross-facility/department parent movement.
  - Public PII.
  - Logout global revocation.
- Security regression suite should include anonymous, USER, SYSTEM, ORG and FACILITY admin.

## 9. Data Integrity and Lifecycle Review

- Unique constraints exist for Organization normalized name/email, Facility Organization+name, Department Facility+name and Patient code.
- Pre-save duplicate checks are followed by database constraints and conflict exception mapping.
- Parent relationships are JPA many-to-one with required parent mappings.
- Account scope and audit organization/facility fields are scalar UUID fields rather than JPA relationships.
- No migration SQL or Flyway/Liquibase.
- Status methods mutate target only; no cascade.
- DELETE semantics are soft status changes.
- Concurrency and PostgreSQL locking behavior remain unverified.

## 10. DTO, Validation and Error Contract Review

Existing error envelope:

- `ApiResponse<T>`: success, message, data, timestamp.
- `ApiErrorResponse`: success, message, data, errors, timestamp, path.
- `GlobalExceptionHandler` maps bean validation, type mismatch, malformed JSON, not found, duplicate, business, access denied, integrity and unexpected errors.
- Security filter emits a custom JSON envelope.

Required checks:

1. invalid pagination
2. invalid sorting
3. duplicate query parameters
4. invalid enum
5. invalid UUID
6. missing required fields
7. malformed JSON
8. duplicate entity
9. not found
10. forbidden/unauthorized
11. integrity violation
12. generic internal error

Language consistency is an ADD/FIX item. 204 endpoints have no success body and must be documented clearly.

## 11. OpenAPI and Documentation Review

- `OpenApiConfiguration` defines Bearer auth.
- `DetailedApiDocumentation` documents 45 operations statically.
- `OpenApiRuntimeIntegrationTest` and `OpenApiConfigurationTest` are test source, not runtime evidence.
- Master checklist confirms 45 routes.
- Existing discovery/admin/patient contracts require runtime schema verification.
- 204 endpoints require no-body response docs.
- Public endpoints must not show bearer security requirements in runtime OpenAPI.
- No Service Catalog endpoint should be added to OpenAPI in Phase 1.

## 12. Test and Postman Coverage Matrix

| Module | Test source coverage | Postman metadata | Runtime status |
|---|---|---|---|
| Health | Unit/controller source | 2 requests | NOT VERIFIED |
| Authentication | Unit/HTTP integration source | RBAC collection auth requests | NOT VERIFIED |
| Admin User | Unit/HTTP integration source | Admin user folder | NOT VERIFIED |
| Organization | Unit/HTTP integration source | Foundation collection | NOT VERIFIED |
| Facility | Unit/HTTP integration source | Foundation collection | NOT VERIFIED |
| Department | Unit/HTTP integration source | Foundation collection | NOT VERIFIED |
| Patient | HTTP integration source | Patient collection | NOT VERIFIED |
| OpenAPI | Configuration/runtime test source | Not primary | NOT VERIFIED |
| PostgreSQL | 1 persistence test source | No database runtime evidence | UNSAFE/NOT VERIFIED |

Postman collection environment values are not inspected or read. This plan performs metadata review and future assertion preparation only. Actual Postman/Newman execution is deferred until Phase 1 modules are implemented and the owner explicitly approves an isolated environment.

## 13. PostgreSQL Test Isolation Proposal

Safe design for later implementation:

1. Disable PostgreSQL test unless a dedicated test profile and explicit flag are both present.
2. Bind the approved test URL explicitly with `@DynamicPropertySource` or test profile properties.
3. Do not reuse `application.properties` localhost/default datasource.
4. Add pre-context guard checking H2/driver/prod profile and database identity.
5. Reject localhost unless explicitly approved as test-only; prohibit production host patterns.
6. Use isolated schema/database with least-privilege account.
7. Define cleanup policy and rollback/transaction behavior.
8. Do not enable destructive operations for unknown environment.
9. Report exact database name/host profile in test evidence, without printing credentials.
10. Keep H2 suite separate from PostgreSQL lock/concurrency suite.

No migration or test execution is part of this plan.

**Execution gate:** Before any PostgreSQL integration test runs, the OWNER must approve the dedicated test database/schema and test identity. H2 isolation and safe test guards may be implemented first; they do not constitute PostgreSQL success.

## 14. Dependency and Implementation Order

1. Safe H2/test infrastructure and PostgreSQL isolation guards.
2. Security/RBAC and the confirmed Facility scope mismatch.
3. Authentication/session lifecycle.
4. Organization/Facility/Department lifecycle and integrity.
5. Patient ownership/sorting/privacy.
6. Public Discovery DTO/query contract.
7. Readiness/validation/error/OpenAPI consistency.
8. Automated H2/runtime verification.
9. PostgreSQL verification after explicit database approval.
10. Postman/Newman verification after environment approval.

Service Catalog is not in implementation dependency order for Phase 1 except as a future consumer of existing Organization/Facility/Department and discovery contracts.

## 15. Risk Register

| Risk | Severity | Related APIs | Mitigation |
|---|---|---|---|
| PostgreSQL test targets default/non-approved database | P0 | 002, 017–045 | Isolation guard + dedicated profile |
| FACILITY ADMIN target-scope mismatch | P1 | 027 | Confirm source call-chain; owner policy; scope helper |
| Logout global revocation policy unresolved | P1 | 006 | OWNER decision before behavior change |
| Public Organization/Facility PII policy unresolved | P1 | 018–019, 024–026 | OWNER-approved public DTO; no Department PII decision is currently evidenced |
| Patient sorting mismatch | P1 | 038, 041 | Centralized sort allowlist after OWNER contract |
| Inactive hierarchy policy unresolved | P1 | 023–036 | OWNER decision before lifecycle implementation |
| Mixed error language | P1 | 001–045 | Common error contract |
| Schema release policy unresolved | P1 | foundation and P1-OWNER-011 | OWNER decides migration/tooling/release policy; no migration test is mandatory before approval |
| H2 behavior mistaken for PostgreSQL behavior | P1 | all data APIs | Separate isolated PostgreSQL suite |
| Postman run against wrong environment | P1 | 001–045 | Explicit environment approval; execution deferred |
| Service Catalog implemented before foundations | P2 | 046–063 dependencies | Keep Phase 1 scope only |

## 16. Phase 1 Acceptance Criteria

- All QC-API-001 through QC-API-045 are accounted for individually.
- **Implementation acceptance:** Safe test guards, confirmed defect fixes and bounded contract changes are present in source.
- **Automated test acceptance:** Relevant H2/unit/HTTP test sources execute successfully only after implementation and runtime execution.
- **Owner approval:** Public PII, lifecycle, auth, patient, migration and PostgreSQL test policy decisions are explicitly approved where required.
- **Environment verification:** Exact isolated PostgreSQL target and schema are approved before PostgreSQL execution.
- **Runtime verification:** Live liveness/readiness, HTTP auth/IDOR/scope, error envelope and OpenAPI document are observed in an approved environment.
- **Postman deferral:** No Postman/Newman execution occurs in Phase 1; collection metadata may be inspected and future assertions prepared.
- A test source file is not runtime evidence.
- H2 success is not PostgreSQL success.
- OpenAPI test source is not proof that a running application exposes the expected document.

## 17. Recommended Implementation Batches

### Batch 1: PostgreSQL test isolation and safe test infrastructure

- **Findings:** P1-FIX-001
- **APIs:** persistence-dependent APIs 017–045
- **Likely files:** PostgreSQL test, test profile/resources and test application configuration
- **Allowed before PostgreSQL approval:** H2/test-context isolation, explicit test datasource binding, fail-closed pre-context guards and guard tests.
- **Implementation acceptance:** Dedicated test guard and datasource binding without default/prod fallback.
- **Automated test acceptance:** Guard tests prove only that unsafe configuration is rejected and H2 isolation works.
- **Not proven by H2:** H2 success does not prove PostgreSQL isolation or PostgreSQL connectivity.
- **PostgreSQL execution gate:** Deferred until the OWNER explicitly approves a dedicated PostgreSQL test database/schema and test identity.
- **Runtime verification:** No PostgreSQL execution occurs before that approval.
- **Environment gate:** PostgreSQL database/schema approval is separate from H2 implementation acceptance.
- **Owner decisions:** P1-OWNER-012
- **Postman:** No execution

### Batch 2: Security/RBAC and Facility scope

- **Findings:** P1-FIX-002
- **APIs:** 010–016, 027
- **Cross-module dependency/review only:** QC-API-041–045 are inspected only for shared RBAC/session implications; implementation ownership remains Batch 5.
- **Likely files:** AuthorizationService, FacilityService, AdministrativeUserService and tests
- **Implementation acceptance:** Confirmed FACILITY scope call mismatch is corrected only for the owner-approved policy
- **Automated test acceptance:** H2/MockMvc scope matrix, role escalation and last-admin tests
- **Runtime verification:** Live HTTP scope matrix later
- **Owner decisions:** P1-OWNER-001
- **Postman:** Metadata review only

### Batch 3: Organization/Facility/Department lifecycle and integrity

- **Findings:** P1-ADD-003
- **APIs:** 017–036
- **Likely files:** Organization/Facility/Department services/entities/repositories
- **Implementation acceptance:** Lifecycle and duplicate behavior implemented only after policy approval
- **Automated test acceptance:** H2 duplicate, inactive hierarchy and status transition tests
- **Runtime verification:** Live HTTP/H2 and later PostgreSQL where concurrency matters
- **Owner decisions:** P1-OWNER-003 and P1-OWNER-004
- **Postman:** Metadata review only

### Batch 4: Authentication and session lifecycle

- **Findings:** none currently confirmed as implementation defect
- **APIs:** 003–009
- **Likely files:** AuthenticationService, AuthController/DTOs and authentication tests
- **Implementation acceptance:** Preserve existing behavior unless owner approval requires a bounded change
- **Automated test acceptance:** Refresh replay/expiry, logout, password change and account status tests
- **Runtime verification:** Live HTTP after environment approval
- **Owner decisions:** P1-OWNER-002 and P1-OWNER-009
- **Postman:** Metadata review only

### Batch 5: Patient ownership, sorting and privacy

- **Findings:** P1-FIX-003
- **APIs:** 037–045
- **Likely files:** Patient controller/service/repository/DTO and tests
- **Implementation acceptance:** Sorting implementation follows owner-approved contract
- **Automated test acceptance:** IDOR, sort allowlist, ownership and PII tests
- **Runtime verification:** Live HTTP after environment approval
- **Owner decisions:** P1-OWNER-006, P1-OWNER-007, P1-OWNER-008
- P1-OWNER-005 remains relevant only if public PII also appears in patient response; the shared public-DTO decision is not a dependency of the patient-owner API by default.
- **Postman:** Metadata review only

### Batch 6: Public Discovery DTO and query contract

- **Findings:** none currently confirmed as implementation defect
- **APIs:** 018–019, 024–026, 031–032, 036
- **Likely files:** public DTO/services/repositories/OpenAPI and discovery tests
- **Implementation acceptance:** Public DTO and location scope reflect approved contract
- **Automated test acceptance:** Anonymous hierarchy, PII, filtering/paging/sort tests
- **Runtime verification:** Live anonymous HTTP
- **Owner decisions:** P1-OWNER-005
- P1-OWNER-008 is not a shared dependency for public discovery because public routes do not change patient admin scope.
- **Postman:** Metadata review only

### Batch 7: Common validation, errors and OpenAPI consistency

- **Findings:** P1-FIX-004, P1-ADD-001, P1-ADD-002
- **APIs:** 001–045
- **Likely files:** DTO constraints, exception handler, health response, OpenAPI configuration
- **Implementation acceptance:** Consistent source contract and readiness schema
- **Automated test acceptance:** 12 error/validation categories and OpenAPI test source
- **Runtime verification:** Live HTTP/OpenAPI document after app startup
- **Owner decisions:** P1-OWNER-010
- **Postman:** Metadata review only

### Batch 8: Final existing API verification preparation

- **Findings:** P1-VERIFY-001 through P1-VERIFY-012
- **APIs:** 001–045
- **Likely files:** test suite and future verification report/metadata checklist
- **Implementation acceptance:** All implementation batches complete
- **Automated test acceptance:** H2/unit/MockMvc suite success
- **Runtime verification:** Isolated PostgreSQL HTTP/OpenAPI verification after approval
- **Postman:** Execution is deferred until environment approval

## 18. Final Verdict

**PLAN COMPLETE — OWNER REVIEW REQUIRED**

- The 45 existing API IDs are reconciled and individually assigned to Phase 1 work.
- 4 FIX findings have direct source evidence.
- 3 ADD findings are bounded supporting capabilities, not new endpoints.
- 12 VERIFY work items remain runtime-dependent.
- 13 OWNER decisions are listed without policy assumptions.
- Severity totals recalculated from FIX/ADD/VERIFY only: P0 2, P1 14, P2 3, P3 0.
- P1-FIX-005 was reclassified out of FIX; schema/release policy is P1-OWNER-011.
- All QC-API-001 through QC-API-045 have explicit traceability rows.
- A test source file, H2 result or OpenAPI test is not runtime evidence.
- Postman/Newman execution is explicitly deferred.

Implementation must not begin until OWNER approves the plan and first bounded batch.

## 19. Change Log

- Recalculated severity totals from every individual FIX, ADD and VERIFY item.
- Clarified P1-FIX-003 as a source-level patient ordering declaration mismatch: effective runtime ordering requires repository and HTTP integration tests.
- Distinguished P1-ADD-001 readiness contract improvement and P1-ADD-003 concurrency-test evidence gap from proven runtime defects.
- Reclassified P1-OWNER-013 as future Audit & Reporting scope with no direct QC-API-001–045 implementation dependency.
- Downgraded P1-FIX-002 from P0 to P1 because confirmed source call-chain mismatch does not itself establish critical security impact; contract violation remains conditional on P1-OWNER-001.
- Corrected P1-FIX-004 dependency to P1-OWNER-010.
- Added exact static-source logout evidence for P1-OWNER-002, including refresh-token and access-JWT session-version behavior.
- Removed Department APIs 031–032 and 036 from P1-OWNER-005; only Organization and Facility public fields remain in that decision.
- Clarified Batch 2 as cross-module RBAC review for QC-API-041–045 only, while Batch 5 owns their implementation.
- Reconciled all severity references to P0 2, P1 14, P2 3, P3 0.
- Reduced FIX findings to confirmed source defects or direct implementation gaps; removed unresolved policy items from FIX.
- Reclassified P1-FIX-005 as P1-OWNER-011; `ddl-auto=update` and missing migration tooling are source facts, not proven existing-API defects.
- Clarified P1-FIX-002 and P1-FIX-003: source behavior is confirmed, while contract violation remains subject to owner policy approval.
- Removed P1-ADD-002 from Batch 2; it is no longer assumed to be in the Admin User validation batch.
- Added explicit owner references to Batch 5 and Batch 6 and explained OWNER-008 as relevant only to patient/admin scope.
- Added a complete 45-row traceability table with method, path, controller/method, findings, batch and evidence status.
- Moved logout, public PII, inactive hierarchy, status/deactivate, patient scope/cardinality and registration/recovery to OWNER decisions.
- Moved audit/report scope and future location discovery from existing-API implementation items to future/owner scope.
- Separated PostgreSQL test isolation from readiness response/schema improvements.
- Added explicit owner approval gates for dedicated PostgreSQL test database/schema.
- Deferred Postman/Newman execution from Phase 1 to later approved runtime verification.
- Added separate implementation, automated-test, owner, environment and runtime acceptance distinctions for every batch.
- Preserved QC-API-001 through QC-API-045 as the only existing implementation scope and QC-API-046 through QC-API-063 outside scope.

## 20. Remaining Evidence Gaps

- Runtime application behavior for all 45 APIs remains NOT VERIFIED.
- The exact PostgreSQL test datasource/target database is not evidence until an isolated database is approved and executed.
- P1-OWNER-001 decides whether the confirmed Facility null-facilityId call-chain is a contract violation.
- P1-OWNER-002 logout policy remains owner-dependent even though static refresh-token/session-revocation behavior is documented.
- Public Department PII is not part of P1-OWNER-005 unless another source fact establishes field-specific public PII exposure.
- P1-OWNER-010 is required for canonical validation/error language and response contract; source message inconsistency is confirmed but policy is not.
- H2 success, OpenAPI test source and Postman metadata are not runtime evidence.

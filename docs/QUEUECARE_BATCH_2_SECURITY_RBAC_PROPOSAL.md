# QUEUECARE — Batch 2 Security & RBAC Proposal

**Prepared:** 2026-12-22  
**Phase:** Read-only inspection and implementation proposal  
**Implementation performed:** No  
**Builds/tests/application/HTTP/database/Postman/Newman:** Not run  
**PostgreSQL:** Not accessed

## 1. Scope and decision boundaries

This proposal is based on the existing source and test code. It covers:

- Authentication and JWT authorization.
- SYSTEM, ORGANIZATION, and FACILITY administrator scopes.
- QC-API-010–016 (Admin User).
- QC-API-027 (Facility update).
- Cross-module authorization review of QC-API-041–045 (Admin Patient).
- AuthorizationService, AdministrativeUserService, FacilityService, SecurityConfig, JWT filter, last-SYSTEM-admin protection, and related regression tests.

No roles, permissions, endpoint paths, or scope semantics are added by this proposal. In the approved Phase 1 plan, Batch 5 owns Patient/Admin Patient implementation. Batch 2 therefore treats QC-API-041–045 as a cross-module RBAC review and test dependency only; implementation ownership must not be duplicated without Owner approval.

This is static-source evidence. Existing test source is not evidence that tests were executed or that runtime behavior was verified. No tests or runtime operations were performed for this proposal.

## 2. Current architecture and authorization flow

### 2.1 Request authentication

1. `SecurityConfig.securityFilterChain` configures stateless sessions, permits the existing public authentication routes and selected public GET routes, requires authentication for other API routes, and enables method security. The security filter chain adds `JwtAuthenticationFilter`.
2. `JwtAuthenticationFilter.doFilterInternal` reads a Bearer token and calls `JwtService.parseClaims`. It obtains the subject account ID and `sessionVersion`, reloads the `Account` from `AccountRepository`, and checks token/session revocation. It constructs `AccountPrincipal` from that database account; authorities are derived from persisted account roles rather than trusting the JWT `roles` claim.
3. Missing, invalid, expired, unknown-account, or stale-session tokens do not establish an authenticated principal. The configured entry point/denied handler emits the existing 401/403 response shape.
4. `AuthorizationService.currentAccount` obtains the authenticated `AccountPrincipal`; `requireAdmin` requires `ROLE_ADMIN` and ACTIVE status. `requireSystemAdmin` additionally requires `AdminScope.SYSTEM`.

Relevant source:

- `src/main/java/org/example/queuecarebackend/identity/security/SecurityConfig.java` — `securityFilterChain`.
- `src/main/java/org/example/queuecarebackend/identity/security/JwtAuthenticationFilter.java` — `doFilterInternal`.
- `src/main/java/org/example/queuecarebackend/identity/security/JwtService.java` — `generateAccessToken`, `parseClaims`.
- `src/main/java/org/example/queuecarebackend/identity/security/AccountPrincipal.java` — `getAuthorities`, `isEnabled`.
- `src/main/java/org/example/queuecarebackend/identity/service/AuthorizationService.java` — `currentAccount`, `requireAdmin`, `requireSystemAdmin`, scope checks.

### 2.2 Scope authorization

`AuthorizationService.ensureOrganizationScope` grants SYSTEM administrators access, grants ORGANIZATION administrators access only when the requested organization matches their persisted organization ID, and denies FACILITY administrators organization-level management.

`AuthorizationService.ensureFacilityScope` grants SYSTEM administrators access, grants ORGANIZATION administrators access only within their organization, and grants FACILITY administrators access only when a non-null facility ID matches their assigned facility. These methods operate on the authenticated account loaded by the JWT filter.

### 2.3 Admin User routes

`AdminUserController` maps QC-API-010–016 under `/api/v1/admin/users` and has class-level `@PreAuthorize("hasAuthority('ROLE_ADMIN')")`. `AdministrativeUserService` applies the finer scope checks:

- List results are constrained to the actor's SYSTEM, ORGANIZATION, or FACILITY scope; scoped list queries exclude SYSTEM administrators from subordinate-admin results.
- Find/update/status/reset-password target operations use scoped account lookup, preventing out-of-scope target access.
- Creating an administrative account and changing roles require SYSTEM scope.
- Requested admin scope tuples are validated; SYSTEM has no organization/facility assignment, ORGANIZATION requires an existing organization and no facility, and FACILITY requires an existing facility whose parent organization matches the submitted organization.
- Non-admin user creation by ORGANIZATION/FACILITY admins is constrained to their scope.
- The update-profile operation changes profile fields only; role/scope changes use the separate SYSTEM-admin-only route.
- Status changes prevent self-status changes and protect the final active SYSTEM administrator. Role changes protect removal of the final active SYSTEM administrator and revoke account sessions.

Relevant source:

- `identity/controller/AdminUserController.java` — class authorization and `findAll`, `findById`, `create`, `update`, `updateStatus`, `updateRoles`, `resetPassword`.
- `identity/service/AdministrativeUserService.java` — corresponding service methods; `isInScope`, `validateAdminScope`, `enforceUserCreationScope`, `isLastActiveSystemAdmin`, and `isLastActiveSystemAdminAfterRoleChange`.
- `identity/repository/AccountRepository.java` — scoped account queries and `findActiveSystemAdminsForUpdate`, which uses a pessimistic write lock.

### 2.4 Facility write routes

`FacilityController` requires `ROLE_ADMIN` for create, update, status, and deactivate routes. `FacilityService` then applies persisted scope checks to the existing facility and, on update, to the requested organization.

QC-API-027 (`PUT /api/v1/facilities/{id}`) first checks the existing facility with its organization and facility IDs, then checks the requested organization with a null facility ID. The consequences are separated in Section 3: update of an assigned facility and transfer to a different organization are distinct operations.

Relevant source:

- `facility/controller/FacilityController.java` — `update`.
- `facility/service/FacilityService.java` — `update`, `ensureScope`.
- `identity/service/AuthorizationService.java` — `ensureFacilityScope`.

### 2.5 Patient and Admin Patient routes

The self-service Patient operations use the authenticated account ID in repository lookups; by-ID reads/updates use both patient profile ID and owner account ID. The create path obtains ownership from the authenticated account rather than accepting a client-selected owner. Protected fields are not overwritten by the update request.

`AdminPatientProfileController` has class-level `ROLE_ADMIN` authorization, while every Admin Patient service operation calls `AuthorizationService.requireSystemAdmin`. Thus ORGANIZATION and FACILITY administrators are denied even though they hold `ROLE_ADMIN`.

Relevant source:

- `patient/controller/PatientProfileController.java` — self-service routes.
- `patient/controller/AdminPatientProfileController.java` — `findAll`, `findById`, `create`, `update`, `changeStatus`.
- `patient/service/PatientProfileService.java` — owner-filtered methods and `findAllForSystemAdmin`, `findForSystemAdmin`, `createForSystemAdmin`, `updateForSystemAdmin`, `changeStatusForSystemAdmin`.

### 2.6 Last SYSTEM administrator protection

`AdministrativeUserService.updateStatus` rejects deactivation of the final active SYSTEM administrator. `updateRoles` rejects removing `ROLE_ADMIN` or moving the final active SYSTEM administrator away from SYSTEM scope. Both checks query active SYSTEM admins through the pessimistic-locking repository method before changing state.

Existing test source covers service-level demotion and deactivation, and the concurrency integration test covers simultaneous deactivation. It does not currently establish concurrent demotion/role-scope-change behavior at integration level.

Relevant source and test:

- `identity/service/AdministrativeUserService.java` — `updateStatus`, `updateRoles`, last-admin predicates.
- `identity/repository/AccountRepository.java` — `findActiveSystemAdminsForUpdate`.
- `src/test/java/org/example/queuecarebackend/identity/AdministrativeUserServiceSecurityTest.java` — final-admin demotion/deactivation tests.
- `src/test/java/org/example/queuecarebackend/identity/LastSystemAdminConcurrencyIntegrationTest.java` — concurrent deactivation test.

## 3. Existing API inventory in this proposal

The scope is limited to these existing API IDs and paths. No endpoint is proposed for addition.

| API ID | Method and path | Controller method | Existing service path |
|---|---|---|---|
| QC-API-010 | GET `/api/v1/admin/users` | `AdminUserController.findAll` | `AdministrativeUserService.findAll` |
| QC-API-011 | GET `/api/v1/admin/users/{id}` | `AdminUserController.findById` | `AdministrativeUserService.findById` |
| QC-API-012 | POST `/api/v1/admin/users` | `AdminUserController.create` | `AdministrativeUserService.create` |
| QC-API-013 | PATCH `/api/v1/admin/users/{id}` | `AdminUserController.update` | `AdministrativeUserService.update` |
| QC-API-014 | PATCH `/api/v1/admin/users/{id}/status` | `AdminUserController.updateStatus` | `AdministrativeUserService.updateStatus` |
| QC-API-015 | PATCH `/api/v1/admin/users/{id}/roles` | `AdminUserController.updateRoles` | `AdministrativeUserService.updateRoles` |
| QC-API-016 | POST `/api/v1/admin/users/{id}/reset-password` | `AdminUserController.resetPassword` | `AdministrativeUserService.resetPassword` |
| QC-API-027 | PUT `/api/v1/facilities/{id}` | `FacilityController.update` | `FacilityService.update` |
| QC-API-041 | GET `/api/v1/admin/patients` | `AdminPatientProfileController.findAll` | `PatientProfileService.findAllForSystemAdmin` |
| QC-API-042 | GET `/api/v1/admin/patients/{id}` | `AdminPatientProfileController.findById` | `PatientProfileService.findForSystemAdmin` |
| QC-API-043 | POST `/api/v1/admin/patients` | `AdminPatientProfileController.create` | `PatientProfileService.createForSystemAdmin` |
| QC-API-044 | PATCH `/api/v1/admin/patients/{id}` | `AdminPatientProfileController.update` | `PatientProfileService.updateForSystemAdmin` |
| QC-API-045 | PATCH `/api/v1/admin/patients/{id}/status` | `AdminPatientProfileController.changeStatus` | `PatientProfileService.changeStatusForSystemAdmin` |

## 4. Findings and classification

### F-01 — Facility Admin update of the assigned Facility

**Classification:** Confirmed source behavior; expected policy is unresolved.  
**Source evidence:** `FacilityService.update` calls `ensureScope(existingOrganizationId, existingFacilityId)` and then `ensureScope(requestedOrganizationId, null)`. `AuthorizationService.ensureFacilityScope` permits a FACILITY admin only when the facility ID is non-null and equals the assigned facility. Therefore the second check denies a Facility Admin on this update path, including when the requested organization remains the existing organization. Existing integration test source expects a Facility Admin denial for this route.

This is not classified as a confirmed contract defect because the owner has not approved whether Facility Admins may edit their assigned Facility.

### F-02 — Cross-Organization Facility moves

**Classification:** Confirmed source behavior; policy confirmation recommended.  
**Source evidence:** On update, the source facility must be within the actor's current scope and the requested organization must also pass `ensureFacilityScope`. An ORGANIZATION admin can therefore update only to an organization matching their own organization ID. A FACILITY admin fails the requested-organization check because the target facility ID passed to the check is null. A SYSTEM admin passes both checks. Existing integration test source demonstrates a SYSTEM-admin move between organizations.

Do not treat F-01 approval as permission for cross-Organization moves. Keep these decisions and tests independent.

### F-03 — Client-supplied role and scope

**Classification:** Existing server-side protections confirmed from source; no confirmed privilege-expansion defect found.  
Admin role creation and role changes are SYSTEM-admin-only. The service validates role/scope assignments against existing organization/facility data, including facility-parent organization consistency. User profile updates do not change role/scope. JWT authorities are rebuilt from the database-backed account, not accepted from the JWT role claim.

The implementation proposal adds negative regression tests for forged role/scope assignments and immediate effect of persisted role changes; it does not change policy.

### F-04 — Last SYSTEM administrator protection

**Classification:** Existing protections confirmed from source; concurrent role-change integration evidence is missing.  
Service-level tests cover final-admin demotion and deactivation. The repository query acquires pessimistic write locks over active SYSTEM-admin rows. The concurrency integration test covers simultaneous deactivation but not simultaneous demotion/scope change or a mixed status/role-change race. This is an evidence gap, not proof of a race defect.

### F-05 — Patient ownership and Admin Patient scope

**Classification:** Existing authorization protections confirmed from source; regression coverage incomplete.  
Self-service profile reads/updates are owner-filtered, creation binds ownership to the authenticated account, and the Admin Patient service requires SYSTEM scope for all five operations. Existing tests cover foreign-owner read/update denial, a forged owner field, protected-field handling, SYSTEM-admin CRUD, and ORG/FACILITY-admin denial for the list endpoint.

The existing test for ORG/FACILITY-admin denial exercises only `GET /api/v1/admin/patients`. Static source applies the service guard to detail, create, update, and status methods too, but corresponding denial and no-write regression cases are not present in the inspected test source. This is a test gap, not evidence that those routes currently permit access.

### F-06 — No confirmed exploitable RBAC/IDOR defect identified

The inspected source shows controller-level role checks plus service-level scope/ownership checks for the reviewed paths. No confirmed unauthorized cross-scope access was established from static inspection. This does not substitute for automated test execution or runtime verification.

## 5. Proposed implementation changes by file

The changes below are proposals only. Production behavior changes are gated on Owner decisions and explicit implementation approval.

| File/class | Proposed work |
|---|---|
| `src/test/java/org/example/queuecarebackend/integration/MasterDataWriteApiIntegrationTest.java` | Add separate Facility Admin assigned-facility update and cross-Organization move cases after the Owner decides each behavior. For rejected moves, verify persisted organization and facility fields remain unchanged. |
| `src/test/java/org/example/queuecarebackend/facility/FacilityServiceTest.java` | Add focused service tests for existing-facility scope and requested-organization scope, including the distinction between same-organization update and transfer. |
| `src/main/java/org/example/queuecarebackend/facility/service/FacilityService.java` | Change only if an approved policy requires Facility Admin to edit its assigned facility. Preserve a distinct target-organization authorization check; do not make a facility-admin edit implicitly authorize a move. |
| `src/test/java/org/example/queuecarebackend/identity/AdministrativeUserWriteApiIntegrationTest.java` | Add request-level negative tests showing ORGANIZATION/FACILITY admins cannot create or change an admin role/scope, cannot supply a mismatched facility/organization tuple, and cannot use profile/status fields to alter role or scope. Verify no persisted privilege change. |
| `src/test/java/org/example/queuecarebackend/identity/AdministrativeUserApiIntegrationTest.java` | Retain and extend list/detail/update/status/reset-password target-scope denial coverage for cross-organization and cross-facility targets; verify no side effects for rejected writes. |
| `src/test/java/org/example/queuecarebackend/identity/AdministrativeUserServiceSecurityTest.java` | Add focused service cases for prohibited role/scope transitions and role changes revoking sessions, without changing the existing role policy. |
| `src/test/java/org/example/queuecarebackend/identity/LastSystemAdminConcurrencyIntegrationTest.java` | Add concurrent role-demotion/scope-change coverage and a mixed status/role transition case; verify at least one active SYSTEM admin remains. Use isolated H2 only unless a separate PostgreSQL database/schema is approved for another phase. |
| `src/test/java/org/example/queuecarebackend/patient/PatientProfileApiIntegrationTest.java` | For both ORGANIZATION and FACILITY admins, exercise GET list/detail, POST, PATCH profile, and PATCH status on `/api/v1/admin/patients`. Assert 403 and verify writes leave stored patient data unchanged. |
| `src/main/java/org/example/queuecarebackend/patient/service/PatientProfileService.java` | No change proposed based on current evidence. Patient implementation remains Batch 5-owned. Change only if an approved requirement or a failing authorized regression test establishes a contract violation. |
| `src/main/java/org/example/queuecarebackend/identity/service/AuthorizationService.java` | No semantic change proposed before Owner decisions. If a scope rule changes, centralize the approved predicate here and add unit tests for the full role/scope matrix. |
| `src/main/java/org/example/queuecarebackend/identity/security/SecurityConfig.java`, `JwtAuthenticationFilter.java`, `JwtService.java`, `AccountPrincipal.java` | No production change proposed based on current evidence. Add tests only if a regression demonstrates claims or stale persisted roles can bypass the database-backed authorization flow. |

No endpoint paths, roles, permissions, or database migrations are proposed.

## 6. Regression test plan

### 6.1 Authentication and JWT authorization

- Anonymous access to protected Admin User, Facility write, and Admin Patient operations returns 401.
- Authenticated `ROLE_USER` access to these admin operations returns 403.
- Invalid/expired token, unknown account, locked/inactive account, and stale `sessionVersion` do not establish authentication.
- A token carrying a forged `roles` claim cannot grant `ROLE_ADMIN`; persisted roles remain authoritative.
- After a persisted role change, the old session/token is rejected according to the existing session-revocation behavior.

### 6.2 Admin User and scope matrix

- SYSTEM admin can perform approved Admin User operations and assign only valid SYSTEM/ORGANIZATION/FACILITY tuples.
- ORGANIZATION admin sees and manages only accounts in its organization; FACILITY admin sees and manages only accounts in its facility.
- Neither scoped admin can access a SYSTEM admin or an out-of-scope target by ID.
- ORGANIZATION/FACILITY admins cannot create or promote an account to `ROLE_ADMIN`, change an admin scope, or forge organization/facility scope through request fields.
- Rejected create/update/status/role/reset-password operations have no persisted side effects.

### 6.3 Facility update decision matrix

Run two independent cases after Owner approval:

1. **Assigned-Facility update:** Facility Admin edits non-scope Facility fields while retaining its assigned Facility and Organization. Expected allow/deny must match the explicit decision.
2. **Cross-Organization move:** Facility/Organization Admin attempts to move a Facility to another Organization. Expected allow/deny must match the separate explicit decision; a rejected request must not change the stored Organization.

Also retain SYSTEM-admin behavior and test Organization-admin updates within their organization. Do not infer cross-Organization permission from authorization to edit the current Facility.

### 6.4 Patient/Admin Patient and IDOR

- Self-service owner A cannot read or modify owner B's profile by changing the profile ID.
- Forged `accountId`, patient code, status, or other protected fields cannot reassign ownership or overwrite server-managed values.
- SYSTEM admin can use the existing Admin Patient operations.
- ORGANIZATION/FACILITY admins receive 403 for all five Admin Patient operations, not only list.
- Denied POST/PATCH/status attempts leave profile count and existing records unchanged.
- Nonexistent versus foreign-owned IDs continue using the existing anti-enumeration response behavior where applicable.

### 6.5 Last SYSTEM administrator

- Preserve existing tests for final-admin status deactivation and role demotion.
- Add concurrent role demotion/scope change and mixed status/role requests against the final active SYSTEM admin.
- Assert post-transaction persisted state contains at least one active SYSTEM admin.
- H2 test success is not PostgreSQL concurrency proof.

## 7. Acceptance criteria

### Implementation acceptance

- No change to roles, permissions, or scope semantics without recorded Owner approval.
- Facility assigned-scope editing and cross-Organization transfer remain distinct policy decisions and code paths.
- SYSTEM/ORGANIZATION/FACILITY predicates use authenticated, persisted account scope; request fields cannot confer privileges.
- Admin Patient ownership/admin boundaries remain explicit; implementation ownership stays with Batch 5 unless reassigned.
- Last-SYSTEM-admin protections continue to cover status and role/scope changes.
- No new endpoint paths or database migration are introduced.

### Automated test acceptance

- Existing relevant tests and new approved regression tests pass in the selected isolated H2 contexts.
- Negative authorization tests assert both expected status and absence of persisted writes.
- Concurrency tests assert database postconditions rather than relying only on service mocks.
- Test source files alone do not count as executed evidence.

### Runtime and environment verification

- This proposal does not authorize or claim runtime verification.
- No Postman/Newman execution is included in Batch 2 implementation.
- Any PostgreSQL test requires a separate explicit Owner approval of a dedicated test database/schema; H2 results are not PostgreSQL evidence.

### Owner approval

- Record approval of the role/scope matrix and each policy-dependent Facility behavior before implementing behavior changes.
- Approve any reassignment of QC-API-041–045 implementation ownership before modifying Patient production code in Batch 2.

## 8. Owner decisions required

1. **Facility Admin assigned-Facility update:** Should a FACILITY-scoped admin be allowed to update non-scope fields of its assigned Facility while remaining assigned to it? Current source denies the QC-API-027 update path because the target-organization check supplies a null facility ID.
2. **Cross-Organization Facility moves:** Confirm that only SYSTEM admins may move a Facility across organizations, or state another explicitly approved rule. Current source permits the SYSTEM admin path and scope-checks the actor against both source and destination; no cross-Organization move permission is inferred for scoped admins.
3. **Admin Patient policy:** Confirm that all QC-API-041–045 remain SYSTEM-admin-only, consistent with current `requireSystemAdmin` checks. No new patient-admin role/scope is proposed.
4. **Batch 5 ownership:** Confirm that Patient/Admin Patient behavior changes remain Batch 5-owned; Batch 2 adds only agreed RBAC regression coverage unless ownership is explicitly changed.
5. **Last SYSTEM admin invariant:** Confirm the invariant remains “at least one active SYSTEM admin” and must apply to both status and role/scope changes.

## 9. Recommended implementation order

1. Obtain Owner decisions in Section 8; do not implement policy-dependent behavior before approval.
2. Add/confirm the Admin User request-scope and persisted-role regression tests.
3. Add the separate Facility assigned-edit and cross-Organization move tests using the approved matrix; make a minimal `FacilityService` change only if authorized and required.
4. Add Admin Patient denial and no-write tests for all scoped-admin operations, coordinating implementation ownership with Batch 5.
5. Add last-SYSTEM-admin concurrent role/scope and mixed-transition integration coverage.
6. Run only the explicitly approved isolated H2 tests after implementation authorization. Record exact commands and results; do not claim PostgreSQL or Postman verification.
7. Obtain separate approval before any PostgreSQL, Postman/Newman, or subsequent batch work.

## 10. Review status

This is a read-only proposal, not implementation approval. No source, test, configuration, database, or Postman files were modified. No build, test, application, HTTP, database, PostgreSQL, Postman, or Newman operation was run. Stop here and wait for Owner review and explicit approval.

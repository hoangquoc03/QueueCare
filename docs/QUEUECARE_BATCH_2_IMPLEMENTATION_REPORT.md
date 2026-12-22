# QUEUECARE — Batch 2 Security & RBAC Implementation Report

**Completed:** 2026-12-22  
**Owner decisions:** Implemented as approved  
**Scope:** Batch 2 Packages 2A–2E only  
**PostgreSQL:** Not run or contacted  
**Postman/Newman:** Not run  
**Commit/push:** None

## 1. Outcome

Batch 2 implementation and H2 verification are complete within the approved scope.

- FACILITY administrators can update ordinary fields of their assigned Facility only while its Organization remains unchanged.
- FACILITY administrators cannot update another Facility or move the assigned Facility to another Organization.
- ORGANIZATION administrators can update facilities within their Organization and cannot move one outside it.
- SYSTEM administrator Facility update/move behavior remains unchanged.
- QC-API-041–045 remain SYSTEM-admin-only; only regression tests changed for Patient behavior.
- Admin User regression coverage now exercises role/scope escalation attempts, out-of-scope writes, persisted-role authority, and session revocation.
- H2 concurrency coverage exercises simultaneous demotion, simultaneous scope change, and mixed deactivation/scope change; persisted state retains at least one ACTIVE SYSTEM administrator.
- Focused test groups and the full Gradle suite passed after correction of one obsolete test expectation.

No new role, permission, endpoint path, JWT claim, database schema, or migration was added or changed.

## 2. Owner decisions implemented

| Approved decision | Implementation |
|---|---|
| FACILITY admin may update ordinary fields of assigned Facility while retaining its Organization | `FacilityService.update` keeps the existing Facility scope check and permits a FACILITY-scoped actor only if the requested Organization ID equals the existing Organization ID. |
| Only SYSTEM admin may move a Facility across Organizations | SYSTEM scope still passes source and destination scope checks. ORGANIZATION scope must pass both source and destination checks within its Organization. FACILITY scope is explicitly denied when source and destination Organization IDs differ. |
| QC-API-041–045 remain SYSTEM-admin-only | Production Patient code was not changed. H2 tests now verify ORGANIZATION and FACILITY admins receive 403 on all five existing Admin Patient routes, with denied writes leaving data unchanged. |
| Patient production implementation remains Batch 5-owned | No Patient controller, service, DTO, entity, or repository was changed. |
| At least one ACTIVE SYSTEM admin must remain for status, role, and scope transitions | Existing locking and service guards were not weakened. H2 integration coverage now races demotion, scope changes, and mixed deactivation/scope changes and checks persisted state. |

## 3. Files changed

The following are the Batch 2 changes. Several test files already contained Batch 1A H2 guard changes in the working tree; those guards were retained.

### Production

1. `src/main/java/org/example/queuecarebackend/facility/service/FacilityService.java`
   - In `update`, capture and authorize the existing Facility scope first.
   - For FACILITY scope, require the destination Organization ID to equal the existing Organization ID; reject a move with 403 otherwise.
   - For SYSTEM and ORGANIZATION scope, retain the separate destination Organization authorization check.
   - No change to `AuthorizationService`, Facility create/status/deactivate behavior, validation, uniqueness, transaction boundaries, or response contract.

### Test source

2. `src/test/java/org/example/queuecarebackend/facility/FacilityServiceTest.java`
   - Added service tests for assigned Facility update, another Facility in the same Organization, FACILITY cross-Organization denial, ORGANIZATION same-Organization update and cross-Organization denial, and SYSTEM cross-Organization move.
   - Rejected updates assert the original Facility/Organization values remain unchanged.

3. `src/test/java/org/example/queuecarebackend/integration/MasterDataWriteApiIntegrationTest.java`
   - Added HTTP integration cases for ORGANIZATION and FACILITY same-Organization updates, assigned-Facility-only enforcement, and denied cross-Organization moves.
   - Asserts rejected moves preserve stored Organization/name/address.
   - Existing SYSTEM-admin cross-Organization move case remains.

4. `src/test/java/org/example/queuecarebackend/identity/AdministrativeUserApiIntegrationTest.java`
   - Added a valid signed JWT whose roles claim is elevated while the persisted account remains `ROLE_USER`; Admin User access remains forbidden based on the database-backed role.

5. `src/test/java/org/example/queuecarebackend/identity/AdministrativeUserWriteApiIntegrationTest.java`
   - Added FACILITY-admin admin-account creation denial and mismatched Facility/Organization tuple rejection.
   - Strengthened scoped-admin role escalation requests and verifies persisted roles/scopes remain unchanged.
   - Added profile-update role/scope injection coverage and persisted-field assertions.
   - Added role/scope promotion coverage proving existing access tokens are revoked and a fresh token follows the new persisted role.
   - Existing out-of-scope target write denial coverage remains.

6. `src/test/java/org/example/queuecarebackend/patient/PatientProfileApiIntegrationTest.java`
   - Expanded ORGANIZATION/FACILITY denial coverage across Admin Patient list, detail, create, update, and status routes.
   - Asserts denied create does not change profile count and denied updates do not alter existing profile fields.

7. `src/test/java/org/example/queuecarebackend/identity/LastSystemAdminConcurrencyIntegrationTest.java`
   - Replaced the single deactivation race with three H2 races: concurrent role demotion, concurrent SYSTEM-to-ORGANIZATION scope changes, and mixed deactivation/scope change.
   - Each race checks the persisted invariant after both transactions complete.
   - Disabled bootstrap-admin fixture creation in this isolated test context so the test exercises the final-admin condition against its two controlled actors.

8. `docs/QUEUECARE_BATCH_2_IMPLEMENTATION_REPORT.md`
   - This report.

`AuthorizationService.java`, `AdministrativeUserService.java`, `AccountRepository.java`, `SecurityConfig.java`, JWT production classes, and all Patient production files were not changed.

## 4. Authorization behavior before and after

### Facility update (QC-API-027)

Before: `FacilityService.update` authorized the existing Facility, then invoked the general facility-scope check for the requested Organization with a null Facility ID. This caused FACILITY admins to be denied even when retaining their assigned Facility's Organization.

After:

- SYSTEM admin: existing Facility and destination Organization checks both apply; cross-Organization move remains allowed.
- ORGANIZATION admin: source Facility and destination Organization are separately checked; same-Organization update is allowed and cross-Organization move is denied.
- FACILITY admin: source check must match the assigned Facility; destination must be the same Organization as the existing Facility. The service does not use a null Facility ID as evidence of FACILITY scope.

The authorization change is route-local to Facility update; the shared `AuthorizationService` semantics were not weakened.

### Admin User (QC-API-010–016)

Existing service-side SYSTEM-only requirements for administrative role creation and role changes remain. Scoped administrators cannot use request bodies to grant roles/scopes. A profile update remains profile-only. Authorization derives roles from the persisted account loaded by the JWT filter, not from client-supplied JWT role claims. Role/scope changes continue revoking existing sessions.

### Admin Patient (QC-API-041–045)

All five operations continue to require SYSTEM scope. Only tests changed; Patient production implementation remains untouched and Batch 5-owned.

### Last SYSTEM administrator

Existing pessimistic locking and service guards remain unchanged. The new H2 race scenarios assert from persisted repository state that at least one ACTIVE SYSTEM administrator remains.

## 5. Tests added and security assertions

- **Facility service tests:** distinguish assigned Facility editing from Facility transfer; check Organization Admin and SYSTEM cases; verify denied mutations leave the in-memory Facility unchanged.
- **Facility HTTP tests:** verify all three scope classes through the existing API and confirm rejected transfer attempts preserve persisted Organization and ordinary Facility fields.
- **Admin User tests:** exercise role/scope escalation by ORGANIZATION/FACILITY admins; validate mismatched Facility/Organization assignment; test profile payloads containing role/scope fields; assert no persisted privilege changes after denied writes.
- **JWT authority test:** signs a token with an elevated roles claim while persisted roles remain `ROLE_USER`; the protected Admin User route returns 403.
- **Session revocation test:** promotes a user and assigns SYSTEM scope; the old access token returns 401 after the role/scope change, while a freshly generated token uses the persisted role.
- **Admin Patient tests:** both scoped admin types receive 403 for list/detail/create/update/status; profile count and existing profile state remain unchanged after denied writes.
- **Last-admin H2 test:** races two demotions, two scope changes, then a mixed status/scope pair; each operation pair has one successful transition and one protected rejection, followed by a persisted active-SYSTEM-admin count assertion.

The changed Spring integration test contexts continue to use `H2DatasourceIsolationGuard`. Pure service unit tests do not connect to a datasource.

## 6. Exact focused test commands and results

### Package 2A — Admin User

```text
.\gradlew.bat test --tests "org.example.queuecarebackend.identity.AdministrativeUserWriteApiIntegrationTest" --tests "org.example.queuecarebackend.identity.AdministrativeUserApiIntegrationTest" --tests "org.example.queuecarebackend.identity.AdministrativeUserServiceSecurityTest"
```

Result: **35 tests, 35 passed, 0 failed, 0 errors, 0 skipped.**

### Package 2B — Facility scope update

```text
.\gradlew.bat test --tests "org.example.queuecarebackend.facility.FacilityServiceTest" --tests "org.example.queuecarebackend.integration.MasterDataWriteApiIntegrationTest"
```

The first attempt exposed an obsolete integration assertion that still expected a Facility Admin's assigned-Facility update to return 403. The test was corrected to assert the approved update behavior and the command was rerun.

Final result: **19 tests, 19 passed, 0 failed, 0 errors, 0 skipped.**

### Package 2C — Admin Patient

```text
.\gradlew.bat test --tests "org.example.queuecarebackend.patient.PatientProfileApiIntegrationTest"
```

Result: **17 tests, 17 passed, 0 failed, 0 errors, 0 skipped.**

### Package 2D — Last SYSTEM administrator concurrency

```text
.\gradlew.bat test --tests "org.example.queuecarebackend.identity.LastSystemAdminConcurrencyIntegrationTest"
```

Result: **1 test, 1 passed, 0 failed, 0 errors, 0 skipped.** The one test contains the three concurrent transition scenarios listed above.

### Initial Package 2B attempt

The same Facility-focused command initially completed with **19 tests, 1 failure**: the existing test expected the now-approved assigned-Facility update to be forbidden. That expectation was replaced with allowed update assertions; the rerun passed as recorded above.

## 7. Full Gradle suite

Command:

```text
.\gradlew.bat test
```

Result: **BUILD SUCCESSFUL — 169 tests total, 167 passed, 0 failures, 0 errors, 2 skipped.**

Skipped:

1. `org.example.queuecarebackend.integration.PostgreSqlPersistenceIntegrationTest.persistsOrganizationFacilityAndDepartmentRelations` — environment condition did not enable the test. PostgreSQL was not connected or executed.
2. `org.example.queuecarebackend.identity.JwtServiceSecurityTest.applicationContextBindsJwtSecretFromEnvironment` — required environment condition was not met.

Relevant generated reports:

- HTML: `build/reports/tests/test/index.html`
- XML: `build/test-results/test/TEST-org.example.queuecarebackend.identity.AdministrativeUserWriteApiIntegrationTest.xml`
- XML: `build/test-results/test/TEST-org.example.queuecarebackend.identity.AdministrativeUserApiIntegrationTest.xml`
- XML: `build/test-results/test/TEST-org.example.queuecarebackend.facility.FacilityServiceTest.xml`
- XML: `build/test-results/test/TEST-org.example.queuecarebackend.integration.MasterDataWriteApiIntegrationTest.xml`
- XML: `build/test-results/test/TEST-org.example.queuecarebackend.patient.PatientProfileApiIntegrationTest.xml`
- XML: `build/test-results/test/TEST-org.example.queuecarebackend.identity.LastSystemAdminConcurrencyIntegrationTest.xml`

## 8. Verification boundaries and remaining limitations

- All test execution used the Gradle test task and isolated H2 contexts; no manual application startup or external HTTP request was performed.
- MockMvc integration tests exercised the application within the approved automated tests.
- PostgreSQL was not enabled, contacted, or verified. H2 concurrency success is not PostgreSQL concurrency proof.
- Postman/Newman were not run.
- No production Patient behavior was changed.
- No new endpoints, role model, JWT format, migration, database schema, or production datasource setting was added or modified.
- No credentials, access tokens, or secret values were printed or exposed.
- No commit or push was made.

## 9. Stop condition

Batch 2 implementation and H2 verification are complete. Stop here and wait for Owner review. No Batch 3, PostgreSQL verification, Postman/Newman run, commit, or push is authorized by this report.

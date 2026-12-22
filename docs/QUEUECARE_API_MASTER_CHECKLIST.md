# QUEUECARE — API Master Checklist

**Audit date:** 2026-12-22
**Scope:** Static source/document/Postman metadata audit only
**Safety:** No source, test, Gradle, configuration, Postman, database, migration, secret or Git history changes were made.

## 1. Executive Summary

- Current source contains **45 HTTP operation mappings** across **9 REST controllers**.
- Historical 45-operation inventory is confirmed by recalculation: Health 2, Authentication 7, Admin User 7, Organization 6, Facility 7, Department 7, Patient self-service 4, and Admin Patient 5.
- **18 Service Catalog operations** are individually designed in the approved contract document but have no production implementation:
  - Category administration: 5
  - Medical Service administration: 5
  - Facility offering management: 4
  - Public discovery: 4
- There are **0 exact missing endpoint paths with an approved contract** outside Service Catalog. Future modules have roadmap or scope evidence, but no sufficient endpoint contract to invent concrete paths.
- All 45 existing mappings are **NOT VERIFIED at runtime** in this audit. Test source and Postman metadata provide coverage evidence only.
- Scope decisions are required for 12 additional/target modules: Doctor & Staff, Doctor Profile, Schedule & Availability, Appointment & Booking, Check-in & Queue, Clinical Workflow, Payment & Billing, Notification, Audit & Reporting, File & Document Management, System Configuration, and a separate Hospital Discovery scope decision for location-based discovery.
- Duplicate/overlap findings:
  - 3 deactivation overlaps: Organization `PATCH /status` vs `DELETE`; Facility; Department.
  - No evidence of duplicate paths in current source.

## 2. Audit Method and Limitations

Evidence sources:

- Production controllers and mappings.
- Production services, repositories, DTOs, entities and security configuration.
- OpenAPI configuration/documentation source.
- Test source files and test annotations.
- Postman collection request metadata.
- Existing API contract, roadmap and audit documents.

Not performed:

- Gradle/build/test.
- Spring application startup.
- PostgreSQL/database connection or migration.
- HTTP/Postman/Newman execution.
- Runtime OpenAPI generation.
- Secret/environment value inspection.
- Source or Git modifications.

Therefore, every existing endpoint is static `EXISTING` source evidence and `NOT VERIFIED` runtime evidence unless reliable runtime evidence exists. This audit found no runtime evidence to upgrade that status.

## 3. Status Definitions

- **EXISTING:** A controller method with an HTTP mapping is confirmed in source.
- **DESIGNED:** The endpoint is defined by an approved design/contract document but no corresponding controller exists.
- **MISSING:** No implementation is found and an approved or clearly concrete requirement supplies the capability.
- **NOT VERIFIED:** Runtime/integration behavior was not verified reliably.
- **SCOPE DECISION REQUIRED:** The module/capability is mentioned in roadmap scope but no endpoint contract is approved enough to define exact paths.
- Statuses may be combined, such as `EXISTING + NOT VERIFIED`.

## 4. Module Completeness Overview

| Module | Current completeness | Evidence |
|---|---|---|
| Health & System | Partial existing liveness/readiness | 2 existing operations; readiness datasource behavior static only |
| Authentication & Identity | Partial implementation | 7 existing operations; no password reset/verification contract in source inventory |
| Admin User & RBAC | Partial implementation | 7 existing operations; SYSTEM/ORGANIZATION/FACILITY scope source |
| Organization Management | Partial implementation | 6 existing operations |
| Facility Management | Partial implementation | 7 existing operations |
| Department Management | Partial implementation | 7 existing operations |
| Patient Profile | Partial implementation | 9 existing operations across user/admin |
| Hospital Discovery | Partial implementation | Master-data public GET routes; no separate discovery module/location search |
| Service Catalog | Designed only | 18 operations; no production entity/repository/service/controller/DTO |
| Doctor & Staff Management | Not implemented | Roadmap Phase 4 scope; no exact contract |
| Doctor Profile | Not implemented | Roadmap scope; no exact contract |
| Schedule & Availability | Not implemented | Roadmap Phase 5 scope; no exact contract |
| Appointment & Booking | Not implemented | Roadmap Phase 6 scope; no exact contract |
| Check-in & Queue Management | Not implemented | Roadmap Phases 7/9 scope; no exact contract |
| Clinical Workflow | Not implemented | Roadmap Phases 8/10 scope; no exact contract |
| Payment & Billing | Not implemented | Referenced target scope but no approved API contract in reviewed design |
| Notification | Not implemented | Roadmap Phase 12 scope; no exact contract |
| Audit & Reporting | Partial persistence/No API | AuditRecord/AuditService exist; no audit/report controller |
| File & Document Management | Not implemented | No approved contract or source implementation |
| System Configuration | Not implemented | No approved API contract or source implementation |

## 5. Complete Existing Endpoint Inventory

### Master endpoint table

| ID | Module | Method | Endpoint | Auth | Roles/Scope | Request DTO | Response DTO | Status | Verification | Priority | Evidence |
|---|---|---|---|---|---|---|---|---|---|---|---|
| QC-API-001 | Health & System | GET | `/api/v1/health` | PUBLIC | None | None | `ApiResponse<Map<String,String>>` | EXISTING | NOT VERIFIED | P1 | `common/health/HealthController.health()` |
| QC-API-002 | Health & System | GET | `/api/v1/health/readiness` | PUBLIC | None | None | `ApiResponse<Map<String,String>>` or `ApiErrorResponse` 503 | EXISTING | NOT VERIFIED | P0 | `common/health/HealthController.readiness()` |
| QC-API-003 | Authentication & Identity | POST | `/api/v1/auth/register` | PUBLIC | None | `RegisterRequest` | `ApiResponse<AccountResponse>` | EXISTING | NOT VERIFIED | P1 | `identity/controller/AuthController.register()` |
| QC-API-004 | Authentication & Identity | POST | `/api/v1/auth/login` | PUBLIC | None | `LoginRequest` | `ApiResponse<TokenResponse>` | EXISTING | NOT VERIFIED | P0 | `identity/controller/AuthController.login()` |
| QC-API-005 | Authentication & Identity | POST | `/api/v1/auth/refresh` | PUBLIC | None | `TokenRequest` | `ApiResponse<TokenResponse>` | EXISTING | NOT VERIFIED | P0 | `identity/controller/AuthController.refresh()` |
| QC-API-006 | Authentication & Identity | POST | `/api/v1/auth/logout` | PROTECTED | Authenticated account | `TokenRequest` | `ApiResponse<Void>` | EXISTING | NOT VERIFIED | P1 | `identity/controller/AuthController.logout()` |
| QC-API-007 | Authentication & Identity | GET | `/api/v1/auth/me` | PROTECTED | Authenticated account | None | `ApiResponse<AccountResponse>` | EXISTING | NOT VERIFIED | P1 | `identity/controller/AuthController.me()` |
| QC-API-008 | Authentication & Identity | PATCH | `/api/v1/auth/change-password` | PROTECTED | Authenticated account | `ChangePasswordRequest` | `ApiResponse<AccountResponse>` | EXISTING | NOT VERIFIED | P1 | `identity/controller/AuthController.changePassword()` |
| QC-API-009 | Authentication & Identity | PATCH | `/api/v1/auth/me` | PROTECTED | Authenticated account | `UpdateProfileRequest` | `ApiResponse<AccountResponse>` | EXISTING | NOT VERIFIED | P1 | `identity/controller/AuthController.updateProfile()` |
| QC-API-010 | Admin User & RBAC | GET | `/api/v1/admin/users` | PROTECTED | `ROLE_ADMIN`; SYSTEM/ORG/FACILITY scope | Query: page,size,sort | `ApiResponse<PageResponse<AccountResponse>>` | EXISTING | NOT VERIFIED | P1 | `identity/controller/AdminUserController.findAll()` |
| QC-API-011 | Admin User & RBAC | GET | `/api/v1/admin/users/{id}` | PROTECTED | `ROLE_ADMIN`; scoped | Path UUID | `ApiResponse<AccountResponse>` | EXISTING | NOT VERIFIED | P1 | `identity/controller/AdminUserController.findById()` |
| QC-API-012 | Admin User & RBAC | POST | `/api/v1/admin/users` | PROTECTED | `ROLE_ADMIN`; scoped | `AdminCreateUserRequest` | `ApiResponse<AccountResponse>` | EXISTING | NOT VERIFIED | P1 | `identity/controller/AdminUserController.create()` |
| QC-API-013 | Admin User & RBAC | PATCH | `/api/v1/admin/users/{id}` | PROTECTED | `ROLE_ADMIN`; scoped | `AdminUpdateUserRequest` | `ApiResponse<AccountResponse>` | EXISTING | NOT VERIFIED | P1 | `identity/controller/AdminUserController.update()` |
| QC-API-014 | Admin User & RBAC | PATCH | `/api/v1/admin/users/{id}/status` | PROTECTED | `ROLE_ADMIN`; scoped | `StatusRequest` | `ApiResponse<AccountResponse>` | EXISTING | NOT VERIFIED | P1 | `identity/controller/AdminUserController.updateStatus()` |
| QC-API-015 | Admin User & RBAC | PATCH | `/api/v1/admin/users/{id}/roles` | PROTECTED | SYSTEM admin for role change | `RolesRequest` | `ApiResponse<AccountResponse>` | EXISTING | NOT VERIFIED | P0 | `identity/controller/AdminUserController.updateRoles()` |
| QC-API-016 | Admin User & RBAC | POST | `/api/v1/admin/users/{id}/reset-password` | PROTECTED | `ROLE_ADMIN`; scoped | `ResetPasswordRequest` | `ApiResponse<AccountResponse>` | EXISTING | NOT VERIFIED | P1 | `identity/controller/AdminUserController.resetPassword()` |
| QC-API-017 | Organization Management | POST | `/api/v1/organizations` | PROTECTED | SYSTEM admin only in service | `OrganizationRequest` | `ApiResponse<OrganizationResponse>` | EXISTING | NOT VERIFIED | P1 | `organization/controller/OrganizationController.create()` |
| QC-API-018 | Organization Management | GET | `/api/v1/organizations` | PUBLIC | None | Query: keyword,page,size,sort | `ApiResponse<PageResponse<OrganizationResponse>>` | EXISTING | NOT VERIFIED | P1 | `organization/controller/OrganizationController.findAll()` |
| QC-API-019 | Organization Management | GET | `/api/v1/organizations/{id}` | PUBLIC | Active resource; none | Path UUID | `ApiResponse<OrganizationResponse>` | EXISTING | NOT VERIFIED | P1 | `organization/controller/OrganizationController.findById()` |
| QC-API-020 | Organization Management | PUT | `/api/v1/organizations/{id}` | PROTECTED | SYSTEM/organization scope | `OrganizationRequest` | `ApiResponse<OrganizationResponse>` | EXISTING | NOT VERIFIED | P1 | `organization/controller/OrganizationController.update()` |
| QC-API-021 | Organization Management | PATCH | `/api/v1/organizations/{id}/status` | PROTECTED | Scoped `ROLE_ADMIN` | `StatusUpdateRequest` | `ApiResponse<OrganizationResponse>` | EXISTING | NOT VERIFIED | P1 | `organization/controller/OrganizationController.updateStatus()` |
| QC-API-022 | Organization Management | DELETE | `/api/v1/organizations/{id}` | PROTECTED | Scoped `ROLE_ADMIN` | Path UUID | 204, no response body | EXISTING | NOT VERIFIED | P1 | `organization/controller/OrganizationController.deactivate()` |
| QC-API-023 | Facility Management | POST | `/api/v1/facilities` | PROTECTED | Organization/facility scope; `ROLE_ADMIN` | `FacilityRequest` | `ApiResponse<FacilityResponse>` | EXISTING | NOT VERIFIED | P1 | `facility/controller/FacilityController.create()` |
| QC-API-024 | Facility Management | GET | `/api/v1/facilities` | PUBLIC | None | Query: keyword,address,page,size,sort | `ApiResponse<PageResponse<FacilityResponse>>` | EXISTING | NOT VERIFIED | P1 | `facility/controller/FacilityController.findAll()` |
| QC-API-025 | Facility Management | GET | `/api/v1/facilities/{id}` | PUBLIC | Active hierarchy | Path UUID | `ApiResponse<FacilityResponse>` | EXISTING | NOT VERIFIED | P1 | `facility/controller/FacilityController.findById()` |
| QC-API-026 | Hospital Discovery | GET | `/api/v1/organizations/{organizationId}/facilities` | PUBLIC | Active organization/Facility hierarchy | Query: keyword,address,page,size,sort | `ApiResponse<PageResponse<FacilityResponse>>` | EXISTING | NOT VERIFIED | P1 | `facility/controller/FacilityController.findByOrganization()` |
| QC-API-027 | Facility Management | PUT | `/api/v1/facilities/{id}` | PROTECTED | `ROLE_ADMIN`; scoped | `FacilityRequest` | `ApiResponse<FacilityResponse>` | EXISTING | NOT VERIFIED | P0 | `facility/controller/FacilityController.update()` |
| QC-API-028 | Facility Management | PATCH | `/api/v1/facilities/{id}/status` | PROTECTED | `ROLE_ADMIN`; scoped | `StatusUpdateRequest` | `ApiResponse<FacilityResponse>` | EXISTING | NOT VERIFIED | P1 | `facility/controller/FacilityController.updateStatus()` |
| QC-API-029 | Facility Management | DELETE | `/api/v1/facilities/{id}` | PROTECTED | `ROLE_ADMIN`; scoped | Path UUID | 204, no response body | EXISTING | NOT VERIFIED | P1 | `facility/controller/FacilityController.deactivate()` |
| QC-API-030 | Department Management | POST | `/api/v1/departments` | PROTECTED | `ROLE_ADMIN`; scoped to Facility | `DepartmentRequest` | `ApiResponse<DepartmentResponse>` | EXISTING | NOT VERIFIED | P1 | `department/controller/DepartmentController.create()` |
| QC-API-031 | Department Management | GET | `/api/v1/departments` | PUBLIC | None | Query: keyword,page,size,sort | `ApiResponse<PageResponse<DepartmentResponse>>` | EXISTING | NOT VERIFIED | P1 | `department/controller/DepartmentController.findAll()` |
| QC-API-032 | Department Management | GET | `/api/v1/departments/{id}` | PUBLIC | Active hierarchy | Path UUID | `ApiResponse<DepartmentResponse>` | EXISTING | NOT VERIFIED | P1 | `department/controller/DepartmentController.findById()` |
| QC-API-033 | Department Management | PUT | `/api/v1/departments/{id}` | PROTECTED | `ROLE_ADMIN`; scoped | `DepartmentRequest` | `ApiResponse<DepartmentResponse>` | EXISTING | NOT VERIFIED | P1 | `department/controller/DepartmentController.update()` |
| QC-API-034 | Department Management | PATCH | `/api/v1/departments/{id}/status` | PROTECTED | `ROLE_ADMIN`; scoped | `StatusUpdateRequest` | `ApiResponse<DepartmentResponse>` | EXISTING | NOT VERIFIED | P1 | `department/controller/DepartmentController.updateStatus()` |
| QC-API-035 | Department Management | DELETE | `/api/v1/departments/{id}` | PROTECTED | `ROLE_ADMIN`; scoped | Path UUID | 204, no response body | EXISTING | NOT VERIFIED | P1 | `department/controller/DepartmentController.deactivate()` |
| QC-API-036 | Hospital Discovery | GET | `/api/v1/facilities/{facilityId}/departments` | PUBLIC | Active facility/organization hierarchy | Query: keyword,page,size,sort | `ApiResponse<PageResponse<DepartmentResponse>>` | EXISTING | NOT VERIFIED | P1 | `department/controller/FacilityDepartmentController.findByFacility()` |
| QC-API-037 | Patient Profile | POST | `/api/v1/patients` | PROTECTED | `ROLE_USER`; current account owner | `PatientProfileCreateRequest` | `ApiResponse<PatientProfileResponse>` | EXISTING | NOT VERIFIED | P1 | `patient/controller/PatientProfileController.create()` |
| QC-API-038 | Patient Profile | GET | `/api/v1/patients` | PROTECTED | `ROLE_USER`; current account profiles | Query: page,size,sort | `ApiResponse<PageResponse<PatientProfileResponse>>` | EXISTING | NOT VERIFIED | P1 | `patient/controller/PatientProfileController.findAll()` |
| QC-API-039 | Patient Profile | GET | `/api/v1/patients/{id}` | PROTECTED | `ROLE_USER`; profile owned by current account | Path UUID | `ApiResponse<PatientProfileResponse>` | EXISTING | NOT VERIFIED | P1 | `patient/controller/PatientProfileController.findById()` |
| QC-API-040 | Patient Profile | PATCH | `/api/v1/patients/{id}` | PROTECTED | `ROLE_USER`; profile owned by current account | `PatientProfileUpdateRequest` | `ApiResponse<PatientProfileResponse>` | EXISTING | NOT VERIFIED | P1 | `patient/controller/PatientProfileController.update()` |
| QC-API-041 | Patient Profile | GET | `/api/v1/admin/patients` | PROTECTED | `ROLE_ADMIN` + SYSTEM scope | Query: page,size,sort | `ApiResponse<PageResponse<PatientProfileResponse>>` | EXISTING | NOT VERIFIED | P1 | `patient/controller/AdminPatientProfileController.findAll()` |
| QC-API-042 | Patient Profile | GET | `/api/v1/admin/patients/{id}` | PROTECTED | SYSTEM admin | Path UUID | `ApiResponse<PatientProfileResponse>` | EXISTING | NOT VERIFIED | P1 | `patient/controller/AdminPatientProfileController.findById()` |
| QC-API-043 | Patient Profile | POST | `/api/v1/admin/patients` | PROTECTED | SYSTEM admin | `AdminPatientProfileCreateRequest` | `ApiResponse<PatientProfileResponse>` | EXISTING | NOT VERIFIED | P1 | `patient/controller/AdminPatientProfileController.create()` |
| QC-API-044 | Patient Profile | PATCH | `/api/v1/admin/patients/{id}` | PROTECTED | SYSTEM admin | `PatientProfileUpdateRequest` | `ApiResponse<PatientProfileResponse>` | EXISTING | NOT VERIFIED | P1 | `patient/controller/AdminPatientProfileController.update()` |
| QC-API-045 | Patient Profile | PATCH | `/api/v1/admin/patients/{id}/status` | PROTECTED | SYSTEM admin | `PatientProfileStatusRequest` | `ApiResponse<PatientProfileResponse>` | EXISTING | NOT VERIFIED | P1 | `patient/controller/AdminPatientProfileController.changeStatus()` |

Count reconciliation:

- The 45 mapping count is reproducible by controller mapping count.
- Difference from historical audit: none.
- No endpoint was substituted or added to compensate for overlap.

## 6. Designed Endpoint Inventory

### 6.1 Category administration - 5 operations

| ID | Module | Method | Endpoint | Auth | Request/Response | Status | Verification |
|---|---|---|---|---|---|---|---|
| QC-API-046 | Service Catalog | GET | `/api/v1/admin/organizations/{organizationId}/service-categories` | ROLE_ADMIN scoped | Path orgId, collection query; `ApiResponse<PageResponse<ServiceCategoryResponse>>` | DESIGNED + MISSING | NOT VERIFIED |
| QC-API-047 | Service Catalog | POST | `/api/v1/admin/organizations/{organizationId}/service-categories` | SYSTEM/ORG admin | `CreateServiceCategoryRequest`; `ApiResponse<ServiceCategoryResponse>` | DESIGNED + MISSING | NOT VERIFIED |
| QC-API-048 | Service Catalog | GET | `/api/v1/admin/organizations/{organizationId}/service-categories/{categoryId}` | SYSTEM/ORG admin | Path IDs; `ApiResponse<ServiceCategoryResponse>` | DESIGNED + MISSING | NOT VERIFIED |
| QC-API-049 | Service Catalog | PUT | `/api/v1/admin/organizations/{organizationId}/service-categories/{categoryId}` | SYSTEM/ORG admin | `UpdateServiceCategoryRequest`; `ApiResponse<ServiceCategoryResponse>` | DESIGNED + MISSING | NOT VERIFIED |
| QC-API-050 | Service Catalog | PATCH | `/api/v1/admin/organizations/{organizationId}/service-categories/{categoryId}/status` | SYSTEM/ORG admin | `StatusUpdateRequest`; `ApiResponse<ServiceCategoryResponse>` | DESIGNED + MISSING | NOT VERIFIED |

### 6.2 Organization-level service definitions - 5 operations

| ID | Module | Method | Endpoint | Auth | Request/Response | Status | Verification |
|---|---|---|---|---|---|---|---|
| QC-API-051 | Service Catalog | GET | `/api/v1/admin/organizations/{organizationId}/services` | SYSTEM/ORG admin; Facility read pending | Collection query; `ApiResponse<PageResponse<MedicalServiceResponse>>` | DESIGNED + MISSING | NOT VERIFIED |
| QC-API-052 | Service Catalog | POST | `/api/v1/admin/organizations/{organizationId}/services` | SYSTEM/ORG admin | `CreateMedicalServiceRequest`; `ApiResponse<MedicalServiceResponse>` | DESIGNED + MISSING | NOT VERIFIED |
| QC-API-053 | Service Catalog | GET | `/api/v1/admin/organizations/{organizationId}/services/{serviceId}` | SYSTEM/ORG admin | Path IDs; `ApiResponse<MedicalServiceResponse>` | DESIGNED + MISSING | NOT VERIFIED |
| QC-API-054 | Service Catalog | PUT | `/api/v1/admin/organizations/{organizationId}/services/{serviceId}` | SYSTEM/ORG admin | `UpdateMedicalServiceRequest`; `ApiResponse<MedicalServiceResponse>` | DESIGNED + MISSING | NOT VERIFIED |
| QC-API-055 | Service Catalog | PATCH | `/api/v1/admin/organizations/{organizationId}/services/{serviceId}/status` | SYSTEM/ORG admin | `StatusUpdateRequest`; `ApiResponse<MedicalServiceResponse>` | DESIGNED + MISSING | NOT VERIFIED |

### 6.3 Facility offerings - 4 operations

| ID | Module | Method | Endpoint | Auth | Request/Response | Status | Verification |
|---|---|---|---|---|---|---|---|
| QC-API-056 | Service Catalog | GET | `/api/v1/admin/facilities/{facilityId}/services` | SYSTEM/ORG/FACILITY scoped | Collection query; `ApiResponse<PageResponse<FacilityServiceResponse>>` | DESIGNED + MISSING | NOT VERIFIED |
| QC-API-057 | Service Catalog | PUT | `/api/v1/admin/facilities/{facilityId}/services/{serviceId}` | SYSTEM/ORG/FACILITY scoped | `PutFacilityServiceRequest`; `ApiResponse<FacilityServiceResponse>` | DESIGNED + MISSING | NOT VERIFIED |
| QC-API-058 | Service Catalog | GET | `/api/v1/admin/facilities/{facilityId}/services/{serviceId}` | SYSTEM/ORG/FACILITY scoped | Path IDs; `ApiResponse<FacilityServiceResponse>` | DESIGNED + MISSING | NOT VERIFIED |
| QC-API-059 | Service Catalog | PATCH | `/api/v1/admin/facilities/{facilityId}/services/{serviceId}/status` | SYSTEM/ORG/FACILITY scoped | `StatusUpdateRequest`; `ApiResponse<FacilityServiceResponse>` | DESIGNED + MISSING | NOT VERIFIED |

### 6.4 Public discovery - 4 operations

| ID | Module | Method | Endpoint | Auth | Request/Response | Status | Verification |
|---|---|---|---|---|---|---|---|
| QC-API-060 | Service Catalog | GET | `/api/v1/facilities/{facilityId}/services` | PUBLIC/USER | Public collection query; `ApiResponse<PageResponse<PublicServiceResponse>>` | DESIGNED + MISSING | NOT VERIFIED |
| QC-API-061 | Service Catalog | GET | `/api/v1/departments/{departmentId}/services` | PUBLIC/USER | Public collection query; `ApiResponse<PageResponse<PublicServiceResponse>>` | DESIGNED + MISSING | NOT VERIFIED |
| QC-API-062 | Service Catalog | GET | `/api/v1/facilities/{facilityId}/services/{serviceCode}` | PUBLIC/USER | Canonical serviceCode; `ApiResponse<PublicServiceResponse>` | DESIGNED + MISSING | NOT VERIFIED |
| QC-API-063 | Service Catalog | GET | `/api/v1/departments/{departmentId}/services/{serviceCode}` | PUBLIC/USER | Canonical serviceCode; `ApiResponse<PublicServiceResponse>` | DESIGNED + MISSING | NOT VERIFIED |

The 18 Service Catalog routes are from `docs/QUEUECARE_SERVICE_CATALOG_API_CONTRACT.md`, section 7. They are not confirmed existing just because they are detailed in the contract.

## 7. Missing Endpoint Inventory

### Confirmed missing with concrete contract

**Count: 0 exact endpoint paths.**

All exact proposed paths currently discovered are the 18 Service Catalog DESIGNED + MISSING operations. No exact target endpoint paths are approved for other modules in the reviewed contracts.

### Roadmap-confirmed capabilities, but contract not approved

| Module | Capability | Status | Evidence | Owner decision |
|---|---|---|---|---|
| Doctor & Staff | Doctor profile, Facility/Department assignment, active/working status | SCOPE DECISION REQUIRED | Roadmap Phase 4 | Clinical role/model and permissions |
| Doctor Profile | Account linkage, controlled profile CRUD and privacy | SCOPE DECISION REQUIRED | Roadmap Phase 4 | Account linkage immutability and role model |
| Schedule & Availability | Working schedule, leave, breaks, exceptions, slot/capacity reads | SCOPE DECISION REQUIRED | Roadmap Phase 5 | Slot/timezone/capacity contract |
| Appointment & Booking | Create, read/history, reschedule, cancellation and state transitions | SCOPE DECISION REQUIRED | Roadmap Phase 6 | State machine, idempotency, policy |
| Check-in & Queue | Check-in, ticket generation, call/recall/skip/transfer/cancel | SCOPE DECISION REQUIRED | Roadmap Phases 7/9 | Queue and encounter policies |
| Clinical Workflow | Encounter, service orders/tasks, diagnostics/results/return-to-doctor | SCOPE DECISION REQUIRED | Roadmap Phases 7/8/10/11 | Clinical permission and lifecycle |
| Payment & Billing | Invoice, payment, refund/reconciliation lifecycle | SCOPE DECISION REQUIRED | User scope and roadmap target; no exact reviewed contract | Pricing/provider/refund model |
| Notification | Consent, in-app/provider delivery, retry/status | SCOPE DECISION REQUIRED | Roadmap Phase 12 | Provider and consent policy |
| Audit & Reporting | Audit search/export and operational reports | SCOPE DECISION REQUIRED | Roadmap Phase 13; AuditRecord exists | Tenant scope, privacy, retention |
| File & Document | Upload/reference/authorization for clinical documents | SCOPE DECISION REQUIRED | Target scope examples; no approved contract | Storage/provider/access lifecycle |
| System Configuration | Config/feature/tenant settings API | SCOPE DECISION REQUIRED | User scope list; no approved contract | Whether API surface is required |
| Hospital location discovery | Coordinates/region/location search | SCOPE DECISION REQUIRED | Roadmap Phase 1 prerequisite text | Location representation/search semantics |

This section does not invent endpoint paths or claim exact missing operations.

## 8. Not Verified Endpoint Inventory

All `QC-API-001` through `QC-API-063` require runtime verification unless separately proven outside this audit.

At static inventory level:

- 45 existing operations: NOT VERIFIED.
- 18 designed operations: NOT IMPLEMENTED and NOT VERIFIED.
- No runtime evidence is accepted from controller existence, test source, OpenAPI source or Postman metadata.

Runtime blockers include:

- PostgreSQL/P0 test isolation finding.
- Application startup not executed.
- PostgreSQL not queried.
- Postman collections not executed.
- OpenAPI runtime not checked.

## 9. Duplicate and Overlapping Endpoint Analysis

### Confirmed overlap findings

1. **Organization status overlap:** `PATCH /api/v1/organizations/{id}/status` and `DELETE /api/v1/organizations/{id}` both perform status-management/deactivation behavior. This is overlap, not necessarily duplicate if PATCH supports all statuses and DELETE is soft-deactivate.
2. **Facility status overlap:** `PATCH /api/v1/facilities/{id}/status` and `DELETE /api/v1/facilities/{id}`.
3. **Department status overlap:** `PATCH /api/v1/departments/{id}/status` and `DELETE /api/v1/departments/{id}`.

### Non-duplicate alternatives

- Direct department list and facility-nested department list are collection views over the same data with different scope.
- Organization detail and nested facility list are separate resources.
- Patient owner and admin patient endpoints are separate authorization and scope surfaces.
- Service Catalog category/service/Facility offering/detail paths are contract-distinct resources and no competing separate Department-assignment endpoint is proposed.

## 10. Authentication and Authorization Matrix

| Surface | PUBLIC | USER | SYSTEM ADMIN | ORG ADMIN | FACILITY ADMIN |
|---|---|---|---|---|---|
| Health | Allowed | Allowed | Allowed | Allowed | Allowed |
| Auth public register/login/refresh | Allowed | Allowed | Allowed | Allowed | Allowed |
| Auth account operations | No | Own account | Own account + admin API scope | Own account + admin scope | Own account + admin scope |
| Organization public discovery | Allowed | Allowed | Allowed | Allowed | Allowed |
| Organization writes | No | No | Create; scoped update/status/deactivate | Scoped update/status/deactivate | No direct organization management |
| Facility/Department public discovery | Allowed | Allowed | Allowed | Allowed | Allowed |
| Facility/Department writes | No | No | Allowed per scope | Allowed within organization/facility | Facility assigned scope; implementation finding remains under review |
| Patient owner API | No | Own profiles | No service | No service | No service |
| Admin patient API | No | No | Only SYSTEM in implementation | Denied | Denied |
| Administrative users | No | No | All; role changes | In-organization scope | In-facility scope |
| Service Catalog | Public GET only as designed | Public only; no admin | All as designed | Own org/facilities as designed | Offering scope; read/category pending |

## 11. Request/Response DTO Coverage

Existing covered request/response types include:

- `RegisterRequest`, `LoginRequest`, `TokenRequest`, `ChangePasswordRequest`, `UpdateProfileRequest`.
- `AdminCreateUserRequest`, `AdminUpdateUserRequest`, `StatusRequest`, `RolesRequest`, `ResetPasswordRequest`, `AccountResponse`.
- `OrganizationRequest/Response`, `FacilityRequest/Response`, `DepartmentRequest/Response`.
- `PatientProfileCreateRequest`, `PatientProfileUpdateRequest`, `AdminPatientProfileCreateRequest`, `PatientProfileStatusRequest`, `PatientProfileResponse`.
- Shared `ApiResponse<T>`, `ApiErrorResponse`, `PageResponse<T>`, `StatusUpdateRequest`.

Gaps:

- Public Organization/Facility currently share administrative DTO fields.
- Patient admin and owner sorting contracts differ.
- Admin and discovery validation messages are inconsistent.
- Service Catalog DTOs exist only as text contracts; no Java records/classes.
- Future modules have no approved DTO inventory.

## 12. Entity and Data Model Coverage

Mapped entities:

- `Account`, `RefreshToken`, `AuditRecord`.
- `Organization`, `Facility`, `Department`.
- `PatientProfile`.

Entity relationships:

- Organization-to-Facility one-to-many.
- Facility-to-Department one-to-many.
- Account-to-PatientProfile one-to-many.
- Account-to-RefreshToken one-to-many.
- AuditRecord stores actor/organization/facility IDs as values, not JPA relationships.

Missing data models:

- ServiceCategory, MedicalService and FacilityService.
- Doctor/Staff and profile.
- Specialty and clinical assignments.
- Schedule/slot/capacity/leave.
- Appointment/booking.
- Encounter.
- Queue/ticket/waiting area.
- Service order/task.
- Diagnostic result/document reference.
- Payment/refund/invoice.
- Notification/delivery status.
- Reporting-specific aggregate models are not yet approved.

## 13. OpenAPI Coverage

- `OpenApiConfiguration` supplies bearerAuth and public/security classification.
- `DetailedApiDocumentation` documents and asserts 45 source operations.
- OpenAPI runtime test source exists with H2 isolation guards.
- No runtime OpenAPI document is treated as verified in this audit.
- Service Catalog routes are not in production controller/OpenAPI source.
- Future module contracts require separate endpoint/schema/enum documentation after implementation.

## 14. Postman Collection Coverage

Existing collection metadata:

- `QUEUECARE-Foundation-MasterData.postman_collection.json`: Health and master-data route requests.
- `QUEUECARE-Identity-RBAC.postman_collection.json`: Auth, public/identity/RBAC and admin-user requests.
- `QUEUECARE-Patient-Profile.postman_collection.json`: Patient owner/admin, IDOR, scope and validation requests.

Postman metadata provides route/DTO test intent, not runtime proof. No collection execution occurred.

No Service Catalog or future-module Postman requests exist in the reviewed metadata.

## 15. Test Source Coverage

Static test evidence exists for:

- Health and readiness unit source.
- Authentication, refresh, session revocation, JWT and security exception handling.
- Administrative user service and HTTP integration source.
- Organization, Facility, Department service and HTTP integration source.
- Discovery repository and public HTTP integration source.
- Patient owner/admin HTTP integration and security source.
- OpenAPI configuration/runtime source.
- PostgreSQL persistence test source.

No test source evidence is counted as a passing test. PostgreSQL test safety remains unresolved.

## 16. Module Dependency Matrix

| Module | Depends on | Current dependency evidence |
|---|---|---|
| Foundation | Security/config/error/OpenAPI | Partial existing |
| Organization | Foundation/RBAC | Existing |
| Facility | Organization/RBAC | Existing |
| Department | Facility/Organization/RBAC | Existing |
| Identity/Patient | Foundation/RBAC | Existing |
| Hospital Discovery | Organization/Facility/Department | Existing public master-data GET routes |
| Service Catalog | Organization/Facility/Department/Identity | Approved design only |
| Doctor & Staff | Identity/Organization/Facility/Department | Roadmap scope only |
| Schedule | Doctor/Staff/Facility/Service | Roadmap scope only |
| Appointment | Patient/Service/Doctor/Schedule | Roadmap scope only |
| Check-in | Appointment/Patient/Facility | Roadmap scope only |
| Clinical Workflow | Check-in/Encounter/Doctor/Service | Roadmap scope only |
| Queue | Check-in/Encounter/Facility/Service | Roadmap scope only |
| Payment | Appointment/pricing model | No approved API contract |
| Notification | Lifecycle events/consent | Roadmap scope only |
| Audit/Reporting | Stable domain events/data | Audit entity exists; reporting APIs absent |

## 17. Missing Business Requirements and Owner Decisions

Confirmed pending decisions:

- Public discovery PII/privacy field set.
- FACILITY ADMIN ability to update assigned Facility.
- Inactive Organization/Facility/Department write and reactivation semantics.
- Patient default sorting, sort allowlist and dependent/representative model.
- Patient administrative scope beyond SYSTEM.
- Authentication verification, password recovery and login lockout policy.
- Logout scope: supplied refresh/session or all account sessions.
- PostgreSQL test database isolation and release/migration policy.
- Audit retention, access and export.
- Service Catalog pending fields, availability scope, ETag/precondition and Facility read scope.
- Doctor clinical role/permission model.
- Schedule timezone, slots, capacity and concurrency policy.
- Appointment state machine, idempotency and cancellation/reschedule.
- Check-in/Encounter, queue/waiting-area and clinical permission policy.
- Payment provider, refund, reconciliation and data retention.
- Notification consent and provider behavior.
- Reporting privacy and tenant scope.

## 18. Recommended API Implementation Roadmap

1. **Phase 0 safety/contract closure:** Resolve PostgreSQL test datasource isolation, Facility Admin scope, public PII, patient sorting/ownership and lifecycle decisions.
2. **Foundation verification:** Validate health/readiness, error envelope, validation, OpenAPI and security runtime.
3. **Organization/Facility/Department closure:** Resolve lifecycle and scope gaps while preserving existing 19 operations.
4. **Identity/RBAC closure:** Verify auth, account, refresh/session and scope contracts.
5. **Patient contract closure:** Resolve sort/cardinality/PII and scoped patient administration.
6. **Hospital Discovery:** Complete privacy/location policy and public contracts for existing discovery routes.
7. **Service Catalog:** Implement 18 designed operations after pending owner decisions are closed.
8. **Doctor & Staff:** Implement account/profile/assignment with role model approval.
9. **Schedule & Availability:** Implement resource schedules, slots and concurrency only after catalog/doctor foundations.
10. **Appointment & Booking:** Implement state, capacity, idempotency and audit.
11. **Check-in & Encounter:** Implement separate appointment/encounter lifecycle.
12. **Queue & Waiting Area:** Implement ticket/state/concurrency rules.
13. **Clinical Workflow/Diagnostics/Return-to-Doctor:** Implement authorized orders/tasks/results.
14. **Payment, Notification, Audit/Reporting:** Implement after all authoritative booking/clinical events exist.
15. **Postman/E2E acceptance:** Import/run only in an isolated approved environment.

## 19. Risks and Blockers

P0 blockers:

- PostgreSQL test can be enabled by `DB_URL` without binding it to the Spring datasource.
- Runtime application/PostgreSQL/Postman evidence is absent.

P1 blockers:

- Facility Admin update scope mismatch.
- Public PII exposure through shared DTOs.
- Patient sort and scope policy gaps.
- Inactive parent lifecycle and cascade/reactivation policy undefined.
- Logout behavior and auth lifecycle decisions unresolved.

P2 risks:

- `ddl-auto=update` without migration tooling.
- Mixed validation/error language.
- Missing audit-query/report API.
- No duplicate race verification for H2/PostgreSQL differences.

## 20. Final Verdict

**API inventory is established, but implementation readiness is not complete.**

- 45 existing HTTP operations are confirmed in source.
- 18 Service Catalog operations are confirmed designed but not implemented.
- 0 exact future endpoint paths can be counted as confirmed missing because approved contracts are absent outside Service Catalog.
- 45 existing operations and 18 designed operations are unverified by runtime evidence.
- 12 module/scope decisions require OWNER or contract clarification.
- 3 duplicate/overlap findings concern status/deactivate pairs.
- 20 modules were audited.

The repository is suitable for implementation only after P0 safety, contract decisions and bounded module approval. It is not ready for a complete OWNER Postman acceptance run.

# QUEUECARE Discovery API Source Audit

**Audit date:** 2026-12-29  
**Status:** Source-only audit; no API runtime calls or database access were performed.  
**Scope:** Existing Facility, Facility Service, Medical Service, Doctor, Department, security, error, and related BFF source. This document distinguishes source facts from proposed Discovery behavior.

## 1. Inputs and evidence boundary

- The Backend Requirements v1.1 and prior review were supplied in conversation; a standalone v1.1 source file was not found in the repository or the inspected session artifacts.
- Existing project documents reviewed: [Hospital Discovery API Contract](QUEUECARE_HOSPITAL_DISCOVERY_API_CONTRACT.md), [Hospital Discovery Test Plan](QUEUECARE_HOSPITAL_DISCOVERY_TEST_PLAN.md), [Service Catalog API Contract](QUEUECARE_SERVICE_CATALOG_API_CONTRACT.md), and [Service Catalog Data Model](QUEUECARE_SERVICE_CATALOG_DATA_MODEL.md).
- The existing Service Catalog API Contract labels itself design-only. Its proposed Organization-owned service/category model does not match the current `MedicalService` entity, which has no Organization or category relation. Do not treat that proposal as the implemented contract.
- No tests, builds, migrations, runtime APIs, or databases were executed or queried during this audit.

## 2. Existing endpoint inventory

| Function | Existing endpoint / method | Controller and method | Request / response | Security and source behavior |
|---|---|---|---|---|
| Facility list | `GET /api/v1/facilities` | `FacilityController.findAll` | Query: `keyword`, `address`, `page`, `size`, `sort`; `ApiResponse<PageResponse<FacilityResponse>>` | Anonymous permitted by `SecurityConfig`. Source query returns ACTIVE Facility rows whose Organization is ACTIVE; supports the existing name/address search helper and paging/sorting. |
| Facility detail | `GET /api/v1/facilities/{id}` | `FacilityController.findById` | Path UUID; `ApiResponse<FacilityResponse>` | Anonymous permitted. Service returns 404 for missing/inactive Facility or inactive/missing Organization. |
| Facilities by Organization | `GET /api/v1/organizations/{organizationId}/facilities` | `FacilityController.findByOrganization` | Path UUID; same collection query parameters and page response | Anonymous permitted. Service requires a discoverable ACTIVE Organization; an active parent with no matches yields an empty page. |
| Departments | `GET /api/v1/departments`, `GET /api/v1/facilities/{facilityId}/departments`, `GET /api/v1/departments/{id}` | `DepartmentController`, `FacilityDepartmentController` | Existing `DepartmentResponse` and paged envelopes | Anonymous permitted. Full active-ancestor behavior and established query rules are documented in the existing Hospital Discovery contract. |
| General Medical Service catalog | `GET /api/v1/services` | `MedicalServiceController.listPublic` | Query: page/size/sort; `ApiResponse<PageResponse<MedicalServiceResponse>>` | **Not anonymous in `SecurityConfig`:** no public matcher covers `/api/v1/services`; `anyRequest().authenticated()` applies. Any authenticated role may reach the handler; it has no `ROLE_USER` method guard. Service returns ACTIVE catalog records only. No facility-offering filter or keyword filter. |
| Facility Service administration | `GET /api/v1/admin/facilities/{facilityId}/services`; `POST` same path; `PUT /{id}`; `PATCH /{id}/status` | `FacilityServiceController.list/create/update/changeStatus` | List accepts optional `status` (`ACTIVE`, `INACTIVE`, `ALL`) and returns `ApiResponse<List<FacilityServiceResponse>>`; writes use `FacilityServiceRequest`/`StatusUpdateRequest` | Requires authenticated `ROLE_ADMIN` and service-level Facility/AdminScope checks. No paging, search, or sorting. This Admin route is not a Patient API. |
| Doctor administration list | `GET /api/v1/admin/doctors` | `DoctorAdminController.list` | Optional `facilityId`, `specialtyId`, `status`, `keyword`, `page`, `size`, `sort`; `ApiResponse<PageResponse<DoctorResponse>>` | Requires `ROLE_ADMIN`; `DoctorManagementService` applies SYSTEM/ORGANIZATION/FACILITY scope. Response is an administrative DTO containing sensitive fields; do not reuse for Patient Discovery. |
| Doctor administration detail | `GET /api/v1/admin/doctors/{id}` | `DoctorAdminController.get` | UUID path; `ApiResponse<DoctorResponse>` | Requires `ROLE_ADMIN` and AdminScope. Same sensitive administrative response. |
| Doctor assignments | `GET /api/v1/admin/doctors/{id}/facilities` | `DoctorAdminController.listAssignments` | UUID path; `ApiResponse<List<DoctorFacilityResponse>>` | Requires `ROLE_ADMIN` and AdminScope. Returns assignments, including status and start/end dates; the current list method does not filter to active/current assignments. |
| Doctor services | `GET /api/v1/admin/doctors/{doctorId}/services` | `DoctorServiceController.list` | UUID path; `ApiResponse<List<DoctorServiceResponse>>` | Requires `ROLE_ADMIN`; service checks Doctor and Facility scope. Returns administrative IDs, status, and timestamps; not a Patient response. |
| Doctor self profile/relations | `GET /api/v1/doctors/me`, `/facilities`, `/services` | `DoctorSelfController` | Self DTO/list responses | Requires `ROLE_DOCTOR`. Services derive the Doctor from the current account. These are self APIs, not Patient discovery APIs; profile response contains personal/admin fields. |

### Facility source details

`FacilityResponse` currently serializes `id`, `organizationId`, `name`, `address`, `email`, `phone`, `status`, `createdAt`, and `updatedAt`. The existing public DTO therefore exposes email and phone today. That observed behavior is not a Product Owner privacy approval. The existing Hospital Discovery contract records that contact-field policy as unresolved.

The public Facility repository query uses database-side Specifications and requires both Facility and Organization to be `ACTIVE`; the nested-by-Organization method also checks that the parent is discoverable before querying. Current source uses `DiscoveryQuerySupport`: zero-based `page`, default `size=20`, `size` 1–100, and name sort with an internal stable ID tie-breaker. Existing filter bounds are name keyword 150 and address 500 after normalization. The existing contract documents duplicate scalar validation, literal wildcard escaping, and unknown-parameter behavior.

### Facility Service and Medical Service source details

- `FacilityService` is a `ManyToOne` link to `Facility` and `MedicalService`, unique for the Facility/Service pair. It stores nullable `price` (`BigDecimal`, precision 12, scale 2) and `RecordStatus`.
- `FacilityServiceResponse` currently contains `id`, `facilityId`, `serviceId`, `serviceCode`, `serviceName`, `price`, `basePrice`, `status`, `createdAt`, and `updatedAt`.
- `FacilityServiceRequest` requires `serviceId`; `price` is nullable and constrained to be at least zero when supplied. Create rejects inactive Facility/MedicalService and duplicate links. Activating an existing link rejects an inactive Facility or MedicalService. The administrative list itself selects by Facility and optional link status; it does not join-filter inactive parent/service records.
- `MedicalService` is a global catalog entity with `code` (unique, max 30), `name` (max 150), nullable `description` (max 500), nullable positive `durationMinutes`, nullable `basePrice` (`BigDecimal`, precision 12, scale 2), and status. It has no Organization, category, or currency field in this source.
- The existing `GET /api/v1/services` `MedicalServiceResponse` fields are `id`, `code`, `name`, `description`, `durationMinutes`, `basePrice`, `status`, `createdAt`, and `updatedAt`; the list handler returns active catalog entries only. This global catalog is not a Facility Service list.
- The Facility Service response has no duration or currency field. No `effectivePrice` computation exists in the source; it returns link `price` and catalog `basePrice` separately. The source does not establish which amount Patient UI should treat as final.
- A `ServiceSpecialty` entity and repository exist, but no controller or management service was found that assigns or maintains those links. Their existence alone does not establish a reliable public filter or response field.

### Doctor source details

- `Doctor` has an optional `Account` one-to-one link and fields `doctorCode`, `fullName`, `dateOfBirth`, `gender`, `email`, `phone`, `avatarUrl`, `licenseNumber`, `qualification`, `experienceYears`, `biography`, and status.
- `DoctorResponse` exposes account ID, date of birth, email, phone, license number, status, timestamps, and specialties in addition to profile fields. It is not safe to reuse as a public DTO.
- `DoctorFacility` links Doctor, Facility, and a required Department. It has status, `startDate`, and nullable `endDate`. Admin list queries can establish an assignment exists but do not implement a public “currently valid assignment” policy.
- Both assignment dates are `LocalDate`, not timestamps. Assignment creation rejects `endDate` before `startDate`, but source does not define whether either boundary is inclusive, which date/timezone determines current validity, or how an open-ended assignment is evaluated for public discovery. These are policy gaps, not source defaults.
- `DoctorSpecialty` links Doctor to Specialty and has `primary`; Doctor create/update replaces and validates those links against active Specialty records. This is distinct from the unmanaged `ServiceSpecialty` link. Public display/filtering still requires a privacy/product decision.
- `DoctorService` links Doctor to a FacilityService. Management creation checks active Doctor, FacilityService, Facility and MedicalService, plus an active DoctorFacility assignment at the same Facility. The public contract must independently define which statuses, assignment dates, Department relation, and parent statuses qualify at read time.
- `DoctorFacilityResponse` contains assignment/Doctor/Facility/Department IDs and names, status, start/end dates, and timestamps. `DoctorServiceResponse` contains relation/Doctor/Facility/Service IDs and names, price, status, and timestamps; neither is a public response contract.
- No Patient/public Doctor discovery controller, response DTO, or Doctor public BFF route was found.

## 3. Security findings

`SecurityConfig` is the authorization source of truth for HTTP requests:

- GET requests under `/api/v1/organizations/**`, `/api/v1/facilities/**`, and `/api/v1/departments/**` are `permitAll`.
- Authenticated `/api/v1/admin/**` requests are further role-checked by controller `@PreAuthorize("hasAuthority('ROLE_ADMIN')")`; service code applies AdminScope.
- `/api/v1/doctors/me/**` requires `ROLE_DOCTOR` at the controller.
- Requests not matched by a public/auth endpoint use `.anyRequest().authenticated()`. In particular, `/api/v1/services` and `/api/v1/specialties` currently require authentication at the filter chain, but do not impose `ROLE_USER` at their public-list handlers.
- `OpenApiConfiguration` classifies `MedicalServiceController.listPublic` and `SpecialtyController.publicList` as public operations and removes the documented Bearer requirement. That OpenAPI classification disagrees with `SecurityConfig` for anonymous callers. This is a source-level configuration discrepancy; it was not runtime-tested here.
- A new `GET /api/v1/facilities/{facilityId}/services` or nested Doctor route would match the broad existing GET `/api/v1/facilities/**` `permitAll` rule unless a narrower method-level rule is added. Do not let that matcher accidentally decide the new API's anonymous-vs-ROLE_USER policy.
- `ROLE_ADMIN` carries `AdminScope` values `SYSTEM`, `ORGANIZATION`, or `FACILITY`. Public discovery must not use a client-supplied ID as proof of AdminScope and must never route through an Admin BFF.
- `Account` stores a set of roles and an `AccountStatus` (`ACTIVE`, `INACTIVE`, `LOCKED`, `PENDING_VERIFICATION`). `AccountPrincipal.getAuthorities()` maps every stored role to an authority; source defines no role-priority rule for accounts with multiple roles. A `ROLE_USER` authority check would therefore match an ACTIVE account that also has `ROLE_DOCTOR` or `ROLE_ADMIN`; whether that is the intended Discovery policy is not established.
- `BootstrapSystemAdmin` assigns `ROLE_USER` and `ROLE_ADMIN` to the same account when bootstrap is configured. This proves that a mixed-role combination is supported by source logic, not that any such account exists in a runtime database.
- For a supplied JWT, `JwtAuthenticationFilter` reloads the account, checks the session version, and installs an authenticated principal only when `AccountPrincipal.isEnabled()` is true; `isEnabled()` requires `AccountStatus.ACTIVE`. Missing/stale account/session and inactive, locked, or pending-verification accounts do not get an authenticated principal from this filter; the filter then continues the chain. Source inspection does not establish a Discovery-specific policy for such requests or a runtime result. Since current Facility GET routes are `permitAll`, anonymous access does not require an active account; whether a supplied unusable credential should be treated as anonymous or rejected remains a policy/verification question.

The JWT filter reads the authorization header; the BFF reads the HTTP-only access-token cookie server-side and attaches a Bearer header for Backend calls. The browser does not need a Backend URL or JWT.

In the inspected BFF route handlers, Backend calls are made server-side through `backendRequest`; no direct browser-to-Backend call was found in those routes. The shared client reads `NEXT_PUBLIC_API_BASE_URL`, so verify server/client bundle boundaries before claiming the configured Backend URL cannot reach browser code.

## 4. Error contract

`ApiErrorResponse` is `{success, message, data, errors, timestamp, path}`; each `ApiError` contains `field` and `message`. `GlobalExceptionHandler` maps validation/type/query errors to 400, missing resources to 404, `BusinessException` to its supplied status, data integrity/duplicate conflicts to 409, access denial to 403, and unexpected failures to a generic 500 envelope. The SecurityConfig entry point/denied handler emits the same top-level fields for 401/403.

The source has no dedicated 422 convention or handler. A `BusinessException` can technically carry an `HttpStatus`, but that is not evidence that 422 is an approved API convention; do not put 422 in the contract unless an owner decision and explicit source convention are added.

## 5. Existing BFF boundary and reusable pieces

| Browser → BFF | BFF → Backend | Observation |
|---|---|---|
| `GET /api/facilities` and `GET /api/facilities/{id}` | Existing public Facility GET routes | BFF allowlists discovery query names for the collection, obtains the access token from the HTTP-only cookie, calls `backendRequest`, and forwards the response/error. |
| `GET /api/services` | `GET /api/v1/services` | Generic catalog BFF exists and forwards the cookie token. It is not facility-specific; unauthenticated Backend access is not established by the current SecurityConfig. |
| `GET /api/admin/facilities/{id}/services` | `GET /api/v1/admin/facilities/{facilityId}/services` | Admin-only BFF calls `adminBackendRequest`, which checks active account, `ROLE_ADMIN`, and AdminScope before forwarding. Do not use for Patient. |
| `GET /api/admin/doctors` | `GET /api/v1/admin/doctors` | Admin-only BFF; not a Patient route. No public Doctor BFF route exists. |

`backendRequest` performs server-side fetch, attaches the optional Bearer token, disables caching, and translates Backend errors. `backendErrorResponse` preserves HTTP status/message/field errors but reconstructs a smaller BFF error body and drops Backend `timestamp` and `path`; network failures become a 502. A proposed route must either keep this established BFF envelope deliberately or use a reviewed mapping that preserves the Backend envelope. These patterns are not approval of any proposed endpoint or access policy.

Existing specialized BFF helpers check account state and a role for their own Admin/Doctor APIs (`ACTIVE` plus `ROLE_ADMIN` and AdminScope, or `ACTIVE` plus `ROLE_DOCTOR`). No Patient Discovery BFF route/helper exists in the inspected source. These route-specific checks do not define how a multi-role or inactive account should be treated by future Discovery routes.

## 6. Reuse and gap summary

| Area | Reusable without changing Admin contract | Missing for Patient Discovery |
|---|---|---|
| Facility | Existing public GET list/detail/Organization-scoped list, `FacilityResponse`, active-hierarchy query, shared page/query helper, and existing BFF routes. | Explicit privacy decision for the current contact fields; no changes to those existing response shapes are proposed by this audit. |
| Facility Service | Existing FacilityService/MedicalService persistence, association and status facts; existing shared response/error/pagination infrastructure. | Public scoped endpoint, public DTO, active-chain read query, filtering/paging/sorting contract, price semantics/currency decision, public-field policy, and public BFF route. Do not expose the Admin DTO. |
| Doctor | Existing Doctor/DoctorFacility/DoctorService/DoctorSpecialty relationships and shared pagination/error infrastructure. | Public list query/service/controller/DTO, visibility and assignment validity rules, field allowlist, filters, public security policy, OpenAPI classification, and public BFF route. Do not expose Admin or Doctor Self DTOs. |

## 7. Files read

### Backend source

- [FacilityController.java](../src/main/java/org/example/queuecarebackend/facility/controller/FacilityController.java)
- [Facility.java](../src/main/java/org/example/queuecarebackend/facility/entity/Facility.java)
- [FacilityResponse.java](../src/main/java/org/example/queuecarebackend/facility/dto/FacilityResponse.java)
- [FacilityService.java](../src/main/java/org/example/queuecarebackend/facility/service/FacilityService.java)
- [FacilityRepository.java](../src/main/java/org/example/queuecarebackend/facility/repository/FacilityRepository.java)
- [FacilityServiceController.java](../src/main/java/org/example/queuecarebackend/facilityservice/controller/FacilityServiceController.java)
- [FacilityServiceRequest.java](../src/main/java/org/example/queuecarebackend/facilityservice/dto/FacilityServiceRequest.java)
- [FacilityServiceResponse.java](../src/main/java/org/example/queuecarebackend/facilityservice/dto/FacilityServiceResponse.java)
- [FacilityService entity](../src/main/java/org/example/queuecarebackend/facilityservice/entity/FacilityService.java)
- [FacilityServiceRepository.java](../src/main/java/org/example/queuecarebackend/facilityservice/repository/FacilityServiceRepository.java)
- [FacilityServiceManagementService.java](../src/main/java/org/example/queuecarebackend/facilityservice/service/FacilityServiceManagementService.java)
- [DiscoveryQuerySupport.java](../src/main/java/org/example/queuecarebackend/common/persistence/DiscoveryQuerySupport.java)
- [InvalidDiscoveryQueryException.java](../src/main/java/org/example/queuecarebackend/common/persistence/InvalidDiscoveryQueryException.java)
- [MedicalServiceController.java](../src/main/java/org/example/queuecarebackend/medicalservice/controller/MedicalServiceController.java)
- [MedicalServiceRequest.java](../src/main/java/org/example/queuecarebackend/medicalservice/dto/MedicalServiceRequest.java)
- [MedicalServiceResponse.java](../src/main/java/org/example/queuecarebackend/medicalservice/dto/MedicalServiceResponse.java)
- [MedicalService entity](../src/main/java/org/example/queuecarebackend/medicalservice/entity/MedicalService.java)
- [ServiceSpecialty entity](../src/main/java/org/example/queuecarebackend/medicalservice/entity/ServiceSpecialty.java)
- [MedicalServiceRepository.java](../src/main/java/org/example/queuecarebackend/medicalservice/repository/MedicalServiceRepository.java)
- [ServiceSpecialtyRepository.java](../src/main/java/org/example/queuecarebackend/medicalservice/repository/ServiceSpecialtyRepository.java)
- [MedicalServiceManagementService.java](../src/main/java/org/example/queuecarebackend/medicalservice/service/MedicalServiceManagementService.java)
- [DoctorAdminController.java](../src/main/java/org/example/queuecarebackend/doctor/controller/DoctorAdminController.java)
- [DoctorSelfController.java](../src/main/java/org/example/queuecarebackend/doctor/controller/DoctorSelfController.java)
- [DoctorServiceController.java](../src/main/java/org/example/queuecarebackend/doctor/controller/DoctorServiceController.java)
- [Doctor entity](../src/main/java/org/example/queuecarebackend/doctor/entity/Doctor.java)
- [DoctorFacility entity](../src/main/java/org/example/queuecarebackend/doctor/entity/DoctorFacility.java)
- [DoctorService entity](../src/main/java/org/example/queuecarebackend/doctor/entity/DoctorService.java)
- [DoctorSpecialty entity](../src/main/java/org/example/queuecarebackend/doctor/entity/DoctorSpecialty.java)
- [DoctorResponse.java](../src/main/java/org/example/queuecarebackend/doctor/dto/DoctorResponse.java)
- [DoctorFacilityResponse.java](../src/main/java/org/example/queuecarebackend/doctor/dto/DoctorFacilityResponse.java)
- [DoctorServiceResponse.java](../src/main/java/org/example/queuecarebackend/doctor/dto/DoctorServiceResponse.java)
- [DoctorSpecialtyResponse.java](../src/main/java/org/example/queuecarebackend/doctor/dto/DoctorSpecialtyResponse.java)
- [DoctorRepository.java](../src/main/java/org/example/queuecarebackend/doctor/repository/DoctorRepository.java)
- [DoctorFacilityRepository.java](../src/main/java/org/example/queuecarebackend/doctor/repository/DoctorFacilityRepository.java)
- [DoctorServiceRepository.java](../src/main/java/org/example/queuecarebackend/doctor/repository/DoctorServiceRepository.java)
- [DoctorSpecialtyRepository.java](../src/main/java/org/example/queuecarebackend/doctor/repository/DoctorSpecialtyRepository.java)
- [DoctorManagementService.java](../src/main/java/org/example/queuecarebackend/doctor/service/DoctorManagementService.java)
- [DoctorSelfService.java](../src/main/java/org/example/queuecarebackend/doctor/service/DoctorSelfService.java)
- [DoctorServiceManagementService.java](../src/main/java/org/example/queuecarebackend/doctor/service/DoctorServiceManagementService.java)
- [DepartmentController.java](../src/main/java/org/example/queuecarebackend/department/controller/DepartmentController.java)
- [FacilityDepartmentController.java](../src/main/java/org/example/queuecarebackend/department/controller/FacilityDepartmentController.java)
- [Department.java](../src/main/java/org/example/queuecarebackend/department/entity/Department.java)
- [DepartmentResponse.java](../src/main/java/org/example/queuecarebackend/department/dto/DepartmentResponse.java)
- [DepartmentRepository.java](../src/main/java/org/example/queuecarebackend/department/repository/DepartmentRepository.java)
- [DepartmentService.java](../src/main/java/org/example/queuecarebackend/department/service/DepartmentService.java)
- [Organization.java](../src/main/java/org/example/queuecarebackend/organization/entity/Organization.java)
- [OrganizationRepository.java](../src/main/java/org/example/queuecarebackend/organization/repository/OrganizationRepository.java)
- [SecurityConfig.java](../src/main/java/org/example/queuecarebackend/identity/security/SecurityConfig.java)
- [JwtAuthenticationFilter.java](../src/main/java/org/example/queuecarebackend/identity/security/JwtAuthenticationFilter.java)
- [AccountPrincipal.java](../src/main/java/org/example/queuecarebackend/identity/security/AccountPrincipal.java)
- [Account.java](../src/main/java/org/example/queuecarebackend/identity/entity/Account.java)
- [AccountRole.java](../src/main/java/org/example/queuecarebackend/identity/entity/AccountRole.java)
- [AccountStatus.java](../src/main/java/org/example/queuecarebackend/identity/entity/AccountStatus.java)
- [BootstrapSystemAdmin.java](../src/main/java/org/example/queuecarebackend/identity/BootstrapSystemAdmin.java)
- [AdminScope.java](../src/main/java/org/example/queuecarebackend/identity/entity/AdminScope.java)
- [AuthorizationService.java](../src/main/java/org/example/queuecarebackend/identity/service/AuthorizationService.java)
- [ApiErrorResponse.java](../src/main/java/org/example/queuecarebackend/common/response/ApiErrorResponse.java)
- [ApiError.java](../src/main/java/org/example/queuecarebackend/common/response/ApiError.java)
- [ApiResponse.java](../src/main/java/org/example/queuecarebackend/common/response/ApiResponse.java)
- [PageResponse.java](../src/main/java/org/example/queuecarebackend/common/response/PageResponse.java)
- [GlobalExceptionHandler.java](../src/main/java/org/example/queuecarebackend/common/exception/GlobalExceptionHandler.java)
- [OpenApiConfiguration.java](../src/main/java/org/example/queuecarebackend/common/openapi/OpenApiConfiguration.java)

### BFF source read for the requested BFF contract

- [services/route.ts](../../frontend/src/app/api/services/route.ts)
- [facilities/route.ts](../../frontend/src/app/api/facilities/route.ts)
- [admin/doctors/route.ts](../../frontend/src/app/api/admin/doctors/route.ts)
- [admin/facilities/[id]/services/route.ts](../../frontend/src/app/api/admin/facilities/%5Bid%5D/services/route.ts)
- [backend-client.ts](../../frontend/src/lib/api/backend-client.ts)
- [admin-backend.ts](../../frontend/src/lib/api/admin-backend.ts)
- [doctor-backend.ts](../../frontend/src/lib/api/doctor-backend.ts)
- [backend-response.ts](../../frontend/src/lib/api/backend-response.ts)


# QUEUECARE Service Catalog API Contract

**Phase:** 4.2 — design only
**Status:** Proposed contract; not an approved implementation specification until the pending decisions below are resolved.
**Scope:** Service categories, organization-owned service definitions, facility offerings, and public discovery. No routes or code are created by this document.

## Existing implementation references

- Authorization and scope checks: [AuthorizationService.java](../src/main/java/org/example/queuecarebackend/identity/service/AuthorizationService.java)
- Public query parsing and pagination: [DiscoveryQuerySupport.java](../src/main/java/org/example/queuecarebackend/common/persistence/DiscoveryQuerySupport.java)
- Route-level security: [SecurityConfig.java](../src/main/java/org/example/queuecarebackend/identity/security/SecurityConfig.java)
- OpenAPI security classification: [OpenApiConfiguration.java](../src/main/java/org/example/queuecarebackend/common/openapi/OpenApiConfiguration.java)
- Operation descriptions and schemas: [DetailedApiDocumentation.java](../src/main/java/org/example/queuecarebackend/common/openapi/DetailedApiDocumentation.java)
- Error and response envelopes: [GlobalExceptionHandler.java](../src/main/java/org/example/queuecarebackend/common/exception/GlobalExceptionHandler.java), [ApiResponse.java](../src/main/java/org/example/queuecarebackend/common/response/ApiResponse.java), [PageResponse.java](../src/main/java/org/example/queuecarebackend/common/response/PageResponse.java), [ApiErrorResponse.java](../src/main/java/org/example/queuecarebackend/common/response/ApiErrorResponse.java)
- Audit events: [AuditService.java](../src/main/java/org/example/queuecarebackend/identity/service/AuditService.java)

## 1. Decision labels

- **APPROVED** means an explicit project-owner decision in the Phase 4.2 request. Preserve it.
- **PENDING OWNER APPROVAL** means the recommendation is for review only. It must not be treated as an approved behavior.

## 2. Approved decisions

1. An Organization owns service definitions. Creating a `MedicalService` does not create availability at any Facility. Availability requires an explicit `FacilityService` offering.
2. `FACILITY ADMIN` may manage offerings and Department availability only within their assigned Facility. They may not create, update, or change the status of a `ServiceCategory` or `MedicalService`.
3. A client-supplied ID cannot expand the caller's scope.
4. The organization-level base price belongs to `MedicalService`; a Facility may override it. The override uses the same currency as the base price.
5. Currency defaults to VND, is represented using ISO 4217, and monetary values use `BigDecimal`, never floating-point types. Currency rules must not be hardcoded as database business logic.
6. Service code is required, trimmed and uppercased, and unique within its Organization. The database enforces uniqueness. Service name may be duplicated and has no unique constraint.
7. An inactive category hides its services from public discovery; category status does not cascade to services or offerings.
8. Public responses are returned only when the relevant chain is active: Organization, Facility, Category, Service and FacilityService. Department discovery must also verify the active Department and its Facility relationship.
9. Inactive or non-public resources are not disclosed through public list or detail operations.

## 3. Resource and path design

Admin paths are under `/api/v1/admin/**`. This matches the authenticated admin boundary. Organization and Facility path IDs identify the requested scope; services must still verify that the authenticated principal is authorized for those resources and that each child belongs to the path parent.

Public discovery uses the existing GET resource namespaces:

- `/api/v1/facilities/{facilityId}/services`
- `/api/v1/departments/{departmentId}/services`

Public detail paths use the canonical `serviceCode`, not the internal service UUID:

- `/api/v1/facilities/{facilityId}/services/{serviceCode}`
- `/api/v1/departments/{departmentId}/services/{serviceCode}`

The Facility or Department path supplies the context needed to resolve the Organization-scoped code. Public response bodies do not include internal UUIDs. The existing public Facility/Department UUID path convention is retained for resource scoping.

No separate public category endpoint is proposed for MVP. Discovery responses include the approved category display field. No global, location-free public service list is proposed because offerings and prices are location-specific.

## 4. Shared HTTP and error conventions

- Success and error bodies reuse `ApiResponse<T>`, `PageResponse<T>` and `ApiErrorResponse`; no new global envelope is introduced.
- Create category/service: `201 Created`.
- Read, update, status change, offering upsert and discovery: `200 OK`.
- There are no hard-delete endpoints and no `204` responses in this contract.
- `400 Bad Request`: invalid body, path UUID, query value, duplicate scalar query parameter, invalid pagination/sort or validation failure.
- `401 Unauthorized`: required authentication is absent or invalid.
- `403 Forbidden`: role or scope is insufficient.
- `404 Not Found`: resource does not exist within the requested parent; public operations also return 404 for inactive, cross-parent or otherwise non-public resources to prevent disclosure.
- `409 Conflict`: duplicate code, database uniqueness/FK conflict, invalid status transition, or optimistic-lock conflict if the proposed version strategy is approved.
- `412 Precondition Failed`: stale `If-Match`, only if the proposed ETag strategy is approved and an explicit handler is added.
- `500 Internal Server Error`: unexpected server failure, using the existing error envelope.
- When a request is inside a permitted administrative scope but a child does not belong to its path parent, return 404. When the path parent itself is outside the principal's scope, preserve the current authorization pattern and return 403.

These statuses follow the current `GlobalExceptionHandler` conventions. `DataIntegrityViolationException` already maps to 409; application checks should provide a clearer conflict where possible, while the database remains the concurrency-safe authority.

## 5. Query and pagination contract

Use the existing discovery defaults where applicable: zero-based `page`, default page 0, default `size=20`, allowed size 1–100, and `name,asc` as the default sort. The discovery query helper currently supports only `name,asc` and `name,desc`; its stable ordering adds an ID tie-breaker. For the new service endpoints, use `serviceCode` as a stable secondary ordering for service rows while keeping `name` as the documented sort field.

All collection operations use the rules below unless their row says otherwise:

- A scalar query parameter supplied more than once returns 400, including repeated `sort`.
- Blank text filters are treated as absent after trimming.
- Unknown query parameters are ignored, matching existing discovery behavior.
- `page` must be an integer >= 0. `size` must be an integer from 1 through 100. Malformed, overflowed or out-of-range values return 400.
- Only the sort values listed for that operation are accepted. Multiple sort values, unknown fields and unsupported directions return 400.
- Filters are optional and have no implicit value beyond the stated defaults.
- UUID path/query parameters must parse as UUIDs; malformed values return 400.
- “Idempotent” below describes the resource state. The existing audit pattern may record a new audit event for every successful repeated request.

| Collection | Query parameters | Filter semantics |
|---|---|---|
| Admin categories | `page`, `size`, `sort`, `keyword`, `status` | `sort` is `name,asc` or `name,desc`; keyword searches category name; status is `ACTIVE` or `INACTIVE`. `keyword` max 150 characters. |
| Admin service definitions | `page`, `size`, `sort`, `keyword`, `categoryId`, `status` | `sort` is `name,asc` or `name,desc`; keyword searches service code and name; category is an internal UUID constrained to the path Organization; status is `ACTIVE` or `INACTIVE`. `keyword` max 150 characters. |
| Admin Facility offerings | `page`, `size`, `sort`, `keyword`, `categoryId`, `status`, `availabilityScope` | `sort` is `name,asc` or `name,desc`; keyword searches code/name; filters apply only within the path Facility. The enum values for `availabilityScope` are proposed below and remain pending approval. |
| Public Facility services | `page`, `size`, `sort`, `keyword`, `categoryName` | Active offerings in the path Facility only. `keyword` searches service code/name; `categoryName` is a trimmed, case-insensitive exact match. Each text filter max 150 characters. No status or internal-ID filter is exposed. |
| Public Department services | `page`, `size`, `sort`, `keyword`, `categoryName` | Same filters as Facility discovery, with the additional Department availability and active-parent checks. |

`categoryName` avoids exposing an internal category ID in a public query. If the owner selects a different public category identity, update this contract before implementation.

## 6. Authorization matrix

`ROLE_ADMIN` is necessary but not sufficient for administrative operations. Reuse `AuthorizationService`'s current account, admin-role, organization-scope and facility-scope checks.

| Operation | Anonymous | USER | SYSTEM ADMIN | ORGANIZATION ADMIN | FACILITY ADMIN |
|---|---|---|---|---|---|
| Category list/detail | Deny | Deny | Read all | Read own Organization | **PENDING OWNER APPROVAL:** read-only own Organization to select offerings; recommended yes |
| Category create/update/status | Deny | Deny | All Organizations | Own Organization | Deny |
| Service definition list/detail | Deny | Deny | Read all | Read own Organization | **PENDING OWNER APPROVAL:** read-only own Organization to select offerings; recommended yes |
| Service definition create/update/status | Deny | Deny | All Organizations | Own Organization | Deny |
| Facility offering list/detail | Deny | Deny | All Facilities | Facilities in own Organization | Assigned Facility only |
| Facility offering create/update/status | Deny | Deny | All Facilities | Facilities in own Organization | Assigned Facility only |
| Department availability management through an offering | Deny | Deny | All Facilities | Facilities in own Organization | Assigned Facility only |
| Public Facility/Department discovery | Allow active data only | Allow active data only | Same public representation | Same public representation | Same public representation |

Exact scope rules:

1. Load the Facility/Organization/Department and target service from the database; never authorize using IDs from a request alone.
2. For Organization routes, require `ensureOrganizationScope(organizationId)`. Then verify the target category/service is owned by that same Organization.
3. For Facility routes, resolve the Facility and its Organization, then require `ensureFacilityScope(organizationId, facilityId)`. Verify the service's Organization equals the Facility's Organization.
4. For Department associations, verify the Department belongs to the offering's Facility and that the caller can manage that Facility.
5. For public reads, filter by the full approved active chain in the database query or a service-level predicate; do not fetch a broader result and accidentally return inactive rows.
6. Public list and detail use the same visibility predicate. Missing, inactive and cross-parent public resources produce the same 404 shape.
7. Keep admin and discovery handlers separated by controller/security policy. The public controller must not have a class-level admin `@PreAuthorize`.

The current security filter explicitly permits GET requests under `/api/v1/facilities/**` and `/api/v1/departments/**`; admin paths are authenticated. The current OpenAPI public-operation classifier is an explicit controller allowlist. Add only the new discovery controller/methods to that allowlist; admin operations remain Bearer-protected.

## 7. Endpoint inventory

### 7.1 Category administration

| Method and full path | Purpose/access/scope | Request and validation | Response | Statuses | Idempotent |
|---|---|---|---|---|---|
| `GET /api/v1/admin/organizations/{organizationId}/service-categories` | List categories, including inactive. SYSTEM ADMIN or ORGANIZATION ADMIN in scope. FACILITY ADMIN read is pending approval. | Path: `organizationId` UUID. Query: admin category collection contract. | `ApiResponse<PageResponse<ServiceCategoryResponse>>` | 200; 400, 401, 403, 404 | Yes |
| `POST /api/v1/admin/organizations/{organizationId}/service-categories` | Create category in the path Organization. SYSTEM ADMIN or in-scope ORGANIZATION ADMIN. | `CreateServiceCategoryRequest`; `name` required/nonblank, proposed max 150; optional nullable description, proposed max 500. No `organizationId` in body. | `ApiResponse<ServiceCategoryResponse>` | 201; 400, 401, 403, 404, 409 | No |
| `GET /api/v1/admin/organizations/{organizationId}/service-categories/{categoryId}` | Get category detail, including inactive. Same read access as category list. | Both path IDs UUID; verify category belongs to path Organization. | `ApiResponse<ServiceCategoryResponse>` | 200; 400, 401, 403, 404 | Yes |
| `PUT /api/v1/admin/organizations/{organizationId}/service-categories/{categoryId}` | Replace editable category fields. SYSTEM ADMIN or in-scope ORGANIZATION ADMIN. | `UpdateServiceCategoryRequest`; same field validation as create. `If-Match` version precondition is **PENDING OWNER APPROVAL**. | `ApiResponse<ServiceCategoryResponse>` | 200; 400, 401, 403, 404, 409; proposed 412 for stale ETag | State-idempotent |
| `PATCH /api/v1/admin/organizations/{organizationId}/service-categories/{categoryId}/status` | Set status without cascading status to services or offerings. Same write scope. | `StatusUpdateRequest` (`ACTIVE`/`INACTIVE`). `If-Match` is **PENDING OWNER APPROVAL**. | `ApiResponse<ServiceCategoryResponse>` | 200; 400, 401, 403, 404, 409; proposed 412 for stale ETag | Yes for same target status |

### 7.2 Organization-level service definitions

| Method and full path | Purpose/access/scope | Request and validation | Response | Statuses | Idempotent |
|---|---|---|---|---|---|
| `GET /api/v1/admin/organizations/{organizationId}/services` | List definitions, including inactive. SYSTEM ADMIN or ORGANIZATION ADMIN in scope. FACILITY ADMIN read is pending approval. | Path UUID; query: admin service collection contract. | `ApiResponse<PageResponse<MedicalServiceResponse>>` | 200; 400, 401, 403, 404 | Yes |
| `POST /api/v1/admin/organizations/{organizationId}/services` | Create an organization-owned definition; does not create any offering. SYSTEM ADMIN or in-scope ORGANIZATION ADMIN. | `CreateMedicalServiceRequest`; category UUID must belong to path Organization; service code required and normalized; name required; price/currency constraints as in DTO section. No `organizationId` in body. | `ApiResponse<MedicalServiceResponse>` | 201; 400, 401, 403, 404, 409 | No |
| `GET /api/v1/admin/organizations/{organizationId}/services/{serviceId}` | Get definition detail, including inactive. Same read access as service list. | Path UUIDs; verify service belongs to path Organization. | `ApiResponse<MedicalServiceResponse>` | 200; 400, 401, 403, 404 | Yes |
| `PUT /api/v1/admin/organizations/{organizationId}/services/{serviceId}` | Update editable service definition. SYSTEM ADMIN or in-scope ORGANIZATION ADMIN. | `UpdateMedicalServiceRequest`; category must remain in the path Organization; code normalized before unique check; do not change Organization. `If-Match` is **PENDING OWNER APPROVAL**. | `ApiResponse<MedicalServiceResponse>` | 200; 400, 401, 403, 404, 409; proposed 412 for stale ETag | State-idempotent |
| `PATCH /api/v1/admin/organizations/{organizationId}/services/{serviceId}/status` | Set definition status; no status cascade. Same write scope. | `StatusUpdateRequest`; `If-Match` is **PENDING OWNER APPROVAL**. | `ApiResponse<MedicalServiceResponse>` | 200; 400, 401, 403, 404, 409; proposed 412 for stale ETag | Yes for same target status |

### 7.3 Facility offerings and Department availability

| Method and full path | Purpose/access/scope | Request and validation | Response | Statuses | Idempotent |
|---|---|---|---|---|---|
| `GET /api/v1/admin/facilities/{facilityId}/services` | List all offerings, including inactive, for management. SYSTEM ADMIN, in-scope ORGANIZATION ADMIN, or assigned FACILITY ADMIN. | Path Facility UUID; query: admin offering collection contract. | `ApiResponse<PageResponse<FacilityServiceResponse>>` | 200; 400, 401, 403, 404 | Yes |
| `PUT /api/v1/admin/facilities/{facilityId}/services/{serviceId}` | Create or replace the one offering for a Facility/Service pair. Explicitly creates availability; no Organization inheritance. | `PutFacilityServiceRequest`; both path IDs UUID; validate common Organization. `availabilityScope` is **PENDING OWNER APPROVAL**; if `DEPARTMENTS`, require a nonempty, duplicate-free `departmentIds` set all belonging to this Facility. `FACILITY` requires no department rows. Facility override is nonnegative, has no currency input, and inherits the service currency. Missing-base override behavior is pending; recommended reject. | `ApiResponse<FacilityServiceResponse>` | 201 on insert, 200 on replacement; 400, 401, 403, 404, 409; proposed 412 on stale ETag | Yes for same complete representation |
| `GET /api/v1/admin/facilities/{facilityId}/services/{serviceId}` | Get one offering and its current department mapping for management. Same scope as offering list. | Path IDs UUID; verify exact Facility/Service pair. | `ApiResponse<FacilityServiceResponse>` | 200; 400, 401, 403, 404 | Yes |
| `PATCH /api/v1/admin/facilities/{facilityId}/services/{serviceId}/status` | Set offering status. Same scope as offering list. | `StatusUpdateRequest`; status does not change definition/category status. `If-Match` is **PENDING OWNER APPROVAL**. | `ApiResponse<FacilityServiceResponse>` | 200; 400, 401, 403, 404, 409; proposed 412 for stale ETag | Yes for same target status |

The proposed PUT is a replacement of the offering's complete editable state. For `DEPARTMENTS`, the supplied department set replaces the current association set atomically. Changing `FACILITY` to `DEPARTMENTS` narrows availability; changing `DEPARTMENTS` to `FACILITY` clears that mapping and widens availability. Those transition rules are **PENDING OWNER APPROVAL**. No separate Department-assignment endpoint is proposed because the single offering PUT owns the association and avoids competing update paths.

### 7.4 Public discovery

Public responses never return inactive resources, even when the caller has an authenticated admin token. These operations return the same approved public DTO for anonymous and authenticated requests.

| Method and full path | Purpose/access/scope | Request and validation | Response | Statuses | Idempotent |
|---|---|---|---|---|---|
| `GET /api/v1/facilities/{facilityId}/services` | List currently public services at an active Facility. Anonymous and USER; no write scope. | Facility UUID; public Facility query contract. | `ApiResponse<PageResponse<PublicServiceResponse>>` | 200; 400, 404 | Yes |
| `GET /api/v1/departments/{departmentId}/services` | List services available to an active Department. Anonymous and USER. | Department UUID; public Department query contract. Resolve Facility and verify explicit offering/dept mapping when scope is `DEPARTMENTS`. | `ApiResponse<PageResponse<PublicServiceResponse>>` | 200; 400, 404 | Yes |
| `GET /api/v1/facilities/{facilityId}/services/{serviceCode}` | Public service detail in active Facility context. | Facility UUID and canonical service code. Verify an active offering and full active chain. | `ApiResponse<PublicServiceResponse>` | 200; 400, 404 | Yes |
| `GET /api/v1/departments/{departmentId}/services/{serviceCode}` | Public service detail in active Department context. | Department UUID and canonical service code. Verify the Department/Facility relationship and offering scope. | `ApiResponse<PublicServiceResponse>` | 200; 400, 404 | Yes |

## 8. DTO contract

All DTOs are proposed immutable Java records. UUIDs in admin request/path DTOs are references only and must be resolved and scope-checked by the service.

### 8.1 Requests

```text
CreateServiceCategoryRequest(
    String name,
    String description
)

UpdateServiceCategoryRequest(
    String name,
    String description
)

CreateMedicalServiceRequest(
    UUID categoryId,
    String serviceCode,
    String name,
    String description,
    BigDecimal basePrice,
    String currencyCode
)

UpdateMedicalServiceRequest(
    UUID categoryId,
    String serviceCode,
    String name,
    String description,
    BigDecimal basePrice,
    String currencyCode
)

PutFacilityServiceRequest(
    BigDecimal priceOverride,
    AvailabilityScope availabilityScope,
    Set<UUID> departmentIds
)
```

`StatusUpdateRequest` already exists and contains a non-null `RecordStatus`. For update concurrency, an `If-Match` ETag is recommended but remains **PENDING OWNER APPROVAL**; see the concurrency section. No DTO accepts `organizationId` or `facilityId` for a resource whose scope is already supplied by its path.

### 8.2 Validation and normalization

| Field | Contract |
|---|---|
| Category `name` | Required, `@NotBlank`, trim; normalize with `trim().toLowerCase(Locale.ROOT)` as current master-data entities do. Max 150 is the recommended MVP limit; confirm category name uniqueness separately. |
| Category `description` | Nullable/optional recommendation. Proposed maximum 500 characters. Requiredness and length are **PENDING OWNER APPROVAL**. Blank input becomes null. |
| Service `categoryId` | Required UUID; category must exist and belong to the path Organization. |
| Service `serviceCode` | Required, trim and uppercase before persistence and lookup; unique within Organization. Proposed allowed characters `[A-Z0-9._-]` and max 50 characters are **PENDING OWNER APPROVAL**. Do not silently drop unsupported characters. |
| Service `name` | Required and nonblank; proposed max 150. Duplicates are allowed; never add a service-name unique constraint. |
| Service `description` | Nullable/optional recommendation, proposed max 1000; requiredness, maximum and public exposure are pending. Blank input becomes null. |
| `basePrice` | `BigDecimal`, nullable in the recommended MVP; nonnegative when supplied. Requiredness, precision and scale are pending. |
| `currencyCode` | String ISO 4217 code, maximum/exact width 3; default to `VND` in application code when omitted. Validate against the supported ISO currency set. Do not encode the VND policy in DB logic. |
| `priceOverride` | Nullable `BigDecimal`; nonnegative. It has no currency field: it always inherits the Service currency, enforcing the approved same-currency rule. Whether an override is allowed when base price is absent is pending; recommended reject. |
| `availabilityScope` | Proposed enum exactly `FACILITY`, `DEPARTMENTS`; enum set is pending owner confirmation. Required in offering PUT. |
| `departmentIds` | Set of UUIDs; no duplicates; all must exist and belong to the path Facility. Required nonempty for `DEPARTMENTS`, empty for `FACILITY`. |
| `status` | Reuse `RecordStatus.ACTIVE/INACTIVE`; status change uses the existing `StatusUpdateRequest`. |

Do not add `serviceType` or `estimatedDurationMinutes` until their need and exact contracts are approved.

### 8.3 Responses

Administrative DTOs may include internal UUIDs because they are protected and scoped. Proposed fields:

```text
ServiceCategoryResponse(
    UUID id, UUID organizationId,
    String name, String description, RecordStatus status,
    Instant createdAt, Instant updatedAt
)

MedicalServiceResponse(
    UUID id, UUID organizationId, UUID categoryId,
    String serviceCode, String name, String description,
    BigDecimal basePrice, String currencyCode,
    RecordStatus status,
    Instant createdAt, Instant updatedAt
)

FacilityServiceResponse(
    UUID id, UUID facilityId, UUID serviceId,
    String serviceCode, String serviceName, String categoryName,
    BigDecimal basePrice, BigDecimal priceOverride,
    BigDecimal effectivePrice, String currencyCode,
    AvailabilityScope availabilityScope, Set<UUID> departmentIds,
    RecordStatus status,
    Instant createdAt, Instant updatedAt
)
```

An ETag derived from the entity version is proposed on item GET/write responses, and `If-Match` is proposed on item PUT/PATCH requests. Both are **PENDING OWNER APPROVAL**. If approved, collection rows do not carry a version; clients fetch the item before updating it. If not approved, omit the ETag/precondition and do not claim stale-client updates are prevented.

Recommended public DTO:

```text
PublicServiceResponse(
    String serviceCode,
    String name,
    String description,
    String categoryName,
    MoneyResponse price
)

MoneyResponse(
    BigDecimal amount,
    String currencyCode
)
```

The public DTO intentionally contains no service/category/Facility/Department UUID, status, audit timestamp, organization contact details or administrative metadata. `serviceCode` is the proposed public detail locator. Exposure of code, description, category name and price is **PENDING OWNER APPROVAL**; the field-by-field recommendation is in Section 10. JSON money is represented as a decimal number mapped directly to `BigDecimal`; clients must not construct it through binary floating-point. `Instant` fields in admin DTOs use the existing ISO-8601 timestamp convention.

## 9. OpenAPI and test specifications

### OpenAPI

- Document each of the 18 proposed operations in `DetailedApiDocumentation.java` with method/path, operation ID, purpose, scope description, path/query parameters, request schema, success/error envelope schemas and status codes.
- Admin operations require the existing HTTP Bearer JWT scheme. Public discovery GET operations have no operation-level Bearer requirement.
- Document `AvailabilityScope` values only after approval. Document service code as a public path parameter only after public-field approval.
- Every query parameter has explicit schema type, default, bounds and enum when applicable. Do not expose internal IDs in public query filters.
- Update the current 45-operation hard-coded expected count to 63 only when all 18 endpoints are implemented; retain explicit checks for 13 existing public / 32 existing protected operations plus the 4 newly public and 14 newly protected operations (projected totals: 17 public / 46 protected).
- If optimistic concurrency is approved, document the ETag/`If-Match` headers and 412 response; add an explicit exception mapping because the current global handler does not define 412 behavior.
- Keep all existing OpenAPI response schemas, error envelopes and DELETE 204 behavior unchanged.

### Integration tests

Use synthetic accounts and fixtures in isolated H2 `create-drop` tests; do not use PostgreSQL in the initial feature tests.

1. Anonymous and USER can GET only active public Facility/Department discovery; both cannot call admin operations.
2. SYSTEM ADMIN can manage categories, definitions and offerings across tenants.
3. ORGANIZATION ADMIN can write only within its Organization and its Facilities.
4. FACILITY ADMIN can manage offerings/departments only in the assigned Facility; denied category/service definition writes.
5. Test the pending read-only catalog access for FACILITY ADMIN only if approved.
6. Cross-organization service assignment, cross-facility Department association, mismatched path parents and client-supplied IDs are rejected.
7. Duplicate service codes are normalized then rejected at application and database constraints; two concurrent synthetic requests cannot create duplicate organization-scoped codes.
8. Category inactive hides associated services from public list and detail without changing service/offering status.
9. Organization, Facility, Department, MedicalService or FacilityService inactive excludes the appropriate public results and detail.
10. Facility-wide vs department-scoped offering behavior, both scope transitions, empty Department sets and wrong-parent Departments.
11. Base price, optional override, same-currency guarantee, missing-base override policy and negative/excess-scale validation after price decisions are approved.
12. Public response field whitelist; no internal UUIDs, status, audit metadata or unapproved fields.
13. Query defaults, 1–100 size bounds, sort whitelist, repeated scalar rejection, blank filters, unknown query behavior, stable pagination.
14. Audit success events for category/service/offer create/update/status, department mapping and price changes; verify failures do not leave partial data.
15. Persistence after flush/clear, atomic replacement of department mappings, rollback, and optimistic-lock behavior if approved.
16. Runtime OpenAPI test continues to assert H2 datasource URL/driver and `create-drop` before HTTP; PostgreSQL persistence test remains safely skipped.

PostgreSQL-specific concurrent constraint and isolation verification is a later release gate, not evidence supplied by H2 tests.

## 10. Pending owner decisions

Each recommendation below remains **PENDING OWNER APPROVAL**.

| Decision | Impact | Recommended MVP | Alternative/trade-off |
|---|---|---|---|
| Separate `serviceType` from category? | Adds taxonomy and validation beyond category assignment. | No separate type until a real workflow consumes it. | Add a controlled enum/taxonomy now if categories cannot represent operational type. |
| `estimatedDurationMinutes`? | Affects scheduling and public disclosure. | Defer; no Appointment/Scheduling behavior is in this phase. | Add positive integer minutes now if service discovery must inform booking estimates. |
| Description requiredness and lengths | DTO validation, schema size, search and public disclosure. | Optional nullable; Category 500 and Service 1000 characters as provisional limits. | Require it or choose smaller/longer bounds based on content policy. |
| Other clinical/operational attributes | Scope creep and future module coupling. | Keep catalog descriptive and non-clinical; add only attributes with an immediate consumer. | Add explicitly typed attributes in a future, separately approved workflow. |
| Base price required? | Determines whether a service may be listed/booked without a known price. | Optional nullable; public price is absent/null when not set. | Require it to prevent unpriced offerings. |
| Price precision and scale | DB `NUMERIC(p,s)`, rounding and API validation cannot be finalized without it. | Select a bounded `NUMERIC(p,s)` only after currency/price policy; reject excess scale rather than silently round. | Currency-specific scale validation preserves currency conventions but needs a maintained ISO metadata source. |
| Override when base price is absent? | Determines whether Facility can price an unpriced Organization definition. | Reject override until base is set, preserving a single source currency. | Permit a facility price with the Service's default currency, effectively treating the override as the only price. |
| Audit old/new price values? | Current `AuditRecord` stores action/resource/scope, not changed values. | Record the price-change action/resource and audit metadata; do not log amounts until policy approves. | Extend audit detail storage to capture old/new amounts with access/retention safeguards. |
| Effective-dated prices now? | Requires validity windows, overlap prevention and more complex queries. | Defer to Appointment/Booking unless immediate compliance needs exist. | Add a separate price schedule with nonoverlapping effective ranges and PostgreSQL-specific validation. |
| Inactivate Category with active services | Admin visibility and reactivation policy. | Do not cascade; admin reads show current statuses, public visibility follows the approved inactive-category rule. | Reject category deactivation while active services exist. |
| Reactivation of Organization/Facility | Determines whether already-active offerings become public again. | Because statuses do not cascade, public visibility resumes when the full chain becomes active. | Require an explicit re-approval step before offerings become public again. |
| FACILITY ADMIN read of definitions/categories | Enables selecting eligible services without granting write permission. | Read-only access limited to the assigned Facility's Organization. | Require an Organization Admin to configure offerings. |
| Exact `availabilityScope` enum and transitions | Determines public behavior and replacing Department links. | Use `FACILITY`/`DEPARTMENTS`; PUT replaces the full link set atomically. | Separate facility-wide and department-scoped offering resources to make transitions impossible. |
| Public fields | Privacy, competitive and clinical disclosure. | `serviceCode`, `name`, `categoryName`; description/price only if approved; omit duration for MVP. | Publish description, effective price/currency and duration for richer discovery. |
| Hard deletion policy | Historical references and code reuse. | Soft-state only once referenced; never reuse an organization-scoped code. | Permit hard delete only for never-published, unreferenced records, with a restrictive audit trail. |
| Concurrency strategy | Lost updates to price and availability. | `@Version` plus ETag/`If-Match`, stale precondition returns 412. | Compare-and-set request version returning 409; simpler contract but adds version fields to DTOs. |
| Booking/order historical references | Future appointment/order correctness. | Store immutable service code/name/category and price/currency snapshots on future booking/order records. | Store only a service FK; simpler but cannot reproduce historical label/price after catalog edits. |
| Category-name uniqueness | Duplicate category presentation and filtering. | Unique normalized name per Organization, consistent with master data patterns. | Allow duplicates, relying on category UUID internally; public category-name filtering becomes ambiguous. |

## 11. Implementation boundary

This is a documentation-only contract. It does not create or register routes, change security, make price decisions, or implement the recommended concurrency behavior. Phase 4.3 should not begin until pending decisions that affect schema, validation, public fields, or authorization have an owner decision.

# QUEUECARE Hospital Discovery API Contract

**Status:** Historical Phase 3A discovery contract and design record. The proposal has since been implemented in source for the existing eight Discovery GET routes; this document's as-built status is summarized below. Historical proposals are not approval of unresolved privacy or write-policy questions.

## 0. Current implementation and verification status (2026-12-19)

- All eight public Organization, Facility, and Department Discovery GET routes exist within the 45 mappings across 9 REST controllers. No separate `/discovery/**` route family was added.
- Current list handlers apply database-side active/status and search predicates, matching count queries, and database pagination. Discovery accepts the documented keyword/address filters; page defaults to 0, size to 20 (range 1–100), and sorting to `name,asc` or `name,desc`, with an internal `id,asc` tie-breaker. Duplicate scalar filters/paging/sort values and unsupported query values are rejected as implemented.
- Source and H2 HTTP tests cover active ancestor visibility, filtering/pagination/sorting, and equivalent reads for anonymous, USER, SYSTEM ADMIN, ORGANIZATION ADMIN, and FACILITY ADMIN callers. This is not PostgreSQL verification.
- The OpenAPI registry documents all 45 operations and static tests check route inventory and security metadata. The generated `/api-docs` document and Swagger UI have not been verified at runtime.
- The current Organization/Facility response DTOs include email and phone. Whether those fields should remain public is **undecided**; their presence in the current DTO is not a privacy approval.
- Related decisions still open: whether FACILITY ADMIN may update an in-scope Facility; whether Facility/Department creation under an inactive parent is allowed; whether public Discovery should expose email/phone; Patient `Pageable` sort behavior; PostgreSQL migration/schema strategy; deployment rate limiting, TLS, and CORS. Booking, scheduling, queue, payment, notification, and clinical workflows are not implemented.

The route matrix and implementation notes below preserve the Phase 3A baseline and Phase 3B design history; statements describing missing filters or ancestor checks refer to that earlier baseline unless explicitly marked current.

## 1. Overview

Organization, Facility, and Department already have eight public GET routes that provide the basic discovery reads, including detail and parent-scoped lists. The proposal is to extend these existing routes with discovery search/filter behavior rather than add a second `/discovery/**` route family.

## 2. Source inventory and evidence

The following source was inspected for the current contract and behavior:

| Area | Source |
|---|---|
| Organization | `src/main/java/org/example/queuecarebackend/organization/entity/Organization.java`; `organization/repository/OrganizationRepository.java`; `organization/service/OrganizationService.java`; `organization/controller/OrganizationController.java`; `organization/dto/OrganizationRequest.java`; `organization/dto/OrganizationResponse.java` |
| Facility | `src/main/java/org/example/queuecarebackend/facility/entity/Facility.java`; `facility/repository/FacilityRepository.java`; `facility/service/FacilityService.java`; `facility/controller/FacilityController.java`; `facility/dto/FacilityRequest.java`; `facility/dto/FacilityResponse.java` |
| Department | `src/main/java/org/example/queuecarebackend/department/entity/Department.java`; `department/repository/DepartmentRepository.java`; `department/service/DepartmentService.java`; `department/controller/DepartmentController.java`; `department/controller/FacilityDepartmentController.java`; `department/dto/DepartmentRequest.java`; `department/dto/DepartmentResponse.java` |
| Common API/error/pagination | `src/main/java/org/example/queuecarebackend/common/response/ApiResponse.java`; `ApiErrorResponse.java`; `ApiError.java`; `PageResponse.java`; `common/exception/GlobalExceptionHandler.java`; `ResourceNotFoundException.java`; `common/persistence/RecordStatus.java`; `common/dto/StatusUpdateRequest.java` |
| Security and pagination configuration | `src/main/java/org/example/queuecarebackend/identity/security/SecurityConfig.java`; `identity/service/AuthorizationService.java`; `src/main/resources/application.properties` |
| Tests | `src/test/java/org/example/queuecarebackend/organization/OrganizationServiceTest.java`; `facility/FacilityServiceTest.java`; `department/DepartmentServiceTest.java`; `web/MasterDataControllerTest.java` |
| Project context | `README.md`; `docs/QUEUECARE_PROJECT_AUDIT.md`; `docs/QUEUECARE_IMPLEMENTATION_ROADMAP.md`; `docs/QUEUECARE_SECURITY_HARDENING.md` |
| Postman | `postman/QUEUECARE-Foundation-MasterData.postman_collection.json`; `postman/QUEUECARE-Identity-RBAC.postman_collection.json`; `postman/QUEUECARE-Patient-Profile.postman_collection.json`; `postman/QUEUECARE-Local.postman_environment.json` |

Postman request names, methods, route metadata, folder layout, and variable names were inspected; collections were not run and environment values were not inspected.

### Confirmed data available in source

- Organization: UUID, name, optional email and phone, `ACTIVE`/`INACTIVE` status, created/updated timestamps.
- Facility: UUID, owning Organization, name, address, optional email and phone, status, timestamps.
- Department: UUID, owning Facility, name, optional description, status, timestamps.
- Facility has a required JPA relationship to Organization; Department has a required JPA relationship to Facility. The source also declares normalized-name uniqueness within the applicable parent scope.
- There are no coordinate, opening-hours, specialty, doctor, medical-service, rating, or review fields in these module entities.

### Existing route inventory and duplicate check

All eight of the following routes already exist and are permitted as anonymous GETs by `SecurityConfig`. They are the route targets for the proposed discovery contract:

| Resource | Existing route | Phase 3A source behavior (historical baseline) | Phase 3B design target (historical) |
|---|---|---|---|
| Organization list | `GET /api/v1/organizations` | Paged `OrganizationResponse`; ACTIVE only; page default 20 and sort `name`. No keyword search. | Reuse; add optional `keyword`; retain the existing response DTO and all JSON fields. |
| Organization detail | `GET /api/v1/organizations/{id}` | ACTIVE record only; inactive and missing IDs use the not-found path. | Reuse; require the record itself ACTIVE; retain response DTO/fields. |
| Facility list | `GET /api/v1/facilities` | Paged `FacilityResponse`; ACTIVE only; page default 20 and sort `name`. No search/filter. | Reuse; require Facility and Organization ancestors ACTIVE; add optional `keyword` and `address`; retain response DTO/fields. |
| Facility detail | `GET /api/v1/facilities/{id}` | ACTIVE record only; inactive and missing IDs use the not-found path. | Reuse; require Facility and Organization ACTIVE; retain response DTO/fields. |
| Facilities of Organization | `GET /api/v1/organizations/{organizationId}/facilities` | ACTIVE facilities filtered by Organization ID; first checks that the parent exists, not that it is ACTIVE. | Reuse; missing/inactive Organization => 404; active Organization with no matches => 200 empty page; add optional `keyword` and `address`; retain response DTO/fields. |
| Department list | `GET /api/v1/departments` | Paged `DepartmentResponse`; ACTIVE only; page default 20 and sort `name`. No keyword search. | Reuse; require Department, Facility, and Organization ancestors ACTIVE; add optional `keyword`; retain response DTO/fields. |
| Departments of Facility | `GET /api/v1/facilities/{facilityId}/departments` | ACTIVE departments filtered by Facility ID; first checks that the parent exists, not that it is ACTIVE. | Reuse; missing/inactive Facility or inactive Organization ancestor => 404; active hierarchy with no matches => 200 empty page; add optional `keyword`; retain response DTO/fields. |
| Department detail | `GET /api/v1/departments/{id}` | ACTIVE record only; inactive and missing IDs use the not-found path. | Reuse; require Department, Facility, and Organization ancestors ACTIVE; retain response DTO/fields. |

The candidate `/api/v1/discovery/...` routes would duplicate these existing public read capabilities. **No new route path was added.** Discovery-specific search was implemented as optional query parameters on the existing collection routes. Earlier Phase 3B compatibility guidance to avoid changing DTO shape did not decide whether contact fields should remain publicly exposed; that privacy decision remains open.

Existing non-discovery routes such as POST/PUT/PATCH/DELETE on Organization, Facility, and Department remain administrative operations; this proposal does not change them.

## 3. Shared request and response rules

### Request conventions

- All proposed endpoints are `GET`, have no request body, and return JSON.
- `Accept: application/json` is optional but recommended. `Content-Type` is not needed for a bodyless GET.
- `Authorization: Bearer <JWT>` is optional. These routes are public, and the same public dataset is proposed for anonymous callers and all authenticated roles.
- Path IDs are UUIDs.
- Collection routes accept raw query parameters, which are validated before constructing a `PageRequest`: `page` is zero-based and `size` defaults to 20.
- `page` is zero-based, defaults to 0, and must be >= 0. `size` defaults to 20 and must be between 1 and 100 inclusive. Invalid values return 400; never silently clamp.
- The source sets default sort property `name` but declares no sort whitelist. Clients may request only `sort=name,asc` or `sort=name,desc`; default is `name,asc`. Apply `id,asc` only as an internal deterministic tie-breaker; it is not a client-selectable sort option. Unsupported client sort fields or directions return 400.
- `keyword` (and Facility `address`) are trimmed. Null, empty, or whitespace-only values mean no filter. Matching is case-insensitive but Vietnamese accent-sensitive for MVP (`NỘI` matches `Nội`; `noi` does not match `Nội`). Escape `%` and `_` so they are literal, not SQL wildcard operators. Multiple supplied filters combine with AND.
- Maximum filter lengths derive from mapped source columns: Organization keyword 150; Facility keyword 150 and address 500; Department keyword 150. These are maximum lengths after trimming. Do not invent a separate larger limit.
- Do not add a PostgreSQL accent-insensitive extension or alter collation in this phase.
- Collection query parameters are single-valued: repeating `page`, `size`, `sort`, or an applicable `keyword`/`address` parameter returns HTTP 400, even when repeated values are identical. Unknown query parameters are ignored and do not alter the result.
- Applicable filters are endpoint-specific: Organization accepts `keyword`; Facility accepts `keyword` and `address`; Department accepts `keyword`. A filter not applicable to an endpoint is an unknown query parameter and is ignored.

### Success envelope

Reuse `ApiResponse<T>` and `PageResponse<T>`; do not introduce a separate envelope or replace existing response DTOs. Existing service responses are `OrganizationResponse`, `FacilityResponse`, and `DepartmentResponse`. Phase 3B preserves their JSON field names, types, and meanings exactly.

Paged success example (Organization):

```json
{
  "success": true,
  "message": "Lấy danh sách tổ chức thành công",
  "data": {
    "content": [
      {
        "id": "8b590d7a-1108-4f4b-847d-a5a0461d5e25",
        "name": "Bệnh viện mẫu",
        "email": "contact@example.test",
        "phone": "+84000000000",
        "status": "ACTIVE",
        "createdAt": "2026-01-01T09:00:00Z",
        "updatedAt": "2026-01-01T09:00:00Z"
      }
    ],
    "page": 0,
    "size": 20,
    "totalElements": 1,
    "totalPages": 1
  },
  "timestamp": "2026-01-01T10:00:00Z"
}
```

The existing item DTOs and complete field sets are:

```json
{
  "id": "8b590d7a-1108-4f4b-847d-a5a0461d5e25",
  "name": "Bệnh viện mẫu",
  "email": "contact@example.test",
  "phone": "+84000000000",
  "status": "ACTIVE",
  "createdAt": "2026-01-01T09:00:00Z",
  "updatedAt": "2026-01-01T09:00:00Z"
}
```

```json
{
  "id": "c1ff2135-c0c0-457c-9a9f-45070a625531",
  "organizationId": "8b590d7a-1108-4f4b-847d-a5a0461d5e25",
  "name": "Cơ sở trung tâm",
  "address": "Địa chỉ mẫu",
  "email": "facility@example.test",
  "phone": "+84000000001",
  "status": "ACTIVE",
  "createdAt": "2026-01-01T09:00:00Z",
  "updatedAt": "2026-01-01T09:00:00Z"
}
```

```json
{
  "id": "783c232f-8ca1-46f8-919d-212f0def974b",
  "facilityId": "c1ff2135-c0c0-457c-9a9f-45070a625531",
  "name": "Khoa Nội",
  "description": "Mô tả khoa",
  "status": "ACTIVE",
  "createdAt": "2026-01-01T09:00:00Z",
  "updatedAt": "2026-01-01T09:00:00Z"
}
```

For a detail endpoint, `data` contains one item with the same resource-specific shape, not a page. Example:

```json
{
  "success": true,
  "message": "Lấy thông tin cơ sở y tế thành công",
  "data": {
    "id": "c1ff2135-c0c0-457c-9a9f-45070a625531",
    "organizationId": "8b590d7a-1108-4f4b-847d-a5a0461d5e25",
    "name": "Cơ sở trung tâm",
    "address": "Địa chỉ mẫu",
    "email": "facility@example.test",
    "phone": "+84000000001",
    "status": "ACTIVE",
    "createdAt": "2026-01-01T09:00:00Z",
    "updatedAt": "2026-01-01T09:00:00Z"
  },
  "timestamp": "2026-01-01T10:00:00Z"
}
```

**Separate privacy review item:** Current public DTOs expose Organization/Facility email and phone, status, timestamps, and Department description. This contract makes no claim that these fields are safe for public disclosure. The Phase 3A/3B compatibility design recorded the then-current DTO shape; it did not approve continued public exposure. Review classification and intended audience before deciding whether a future versioned/additive privacy change is needed.

### Error envelope

`GlobalExceptionHandler` returns `ApiErrorResponse` for not-found and binding failures. Example 404:

```json
{
  "success": false,
  "message": "Không tìm thấy cơ sở y tế",
  "data": null,
  "errors": [],
  "timestamp": "2026-01-01T10:00:00Z",
  "path": "/api/v1/facilities/c1ff2135-c0c0-457c-9a9f-45070a625531"
}
```

Example invalid UUID or query validation error:

```json
{
  "success": false,
  "message": "Dữ liệu gửi lên không hợp lệ",
  "data": null,
  "errors": [
    {
      "field": "id",
      "message": "Giá trị không đúng định dạng"
    }
  ],
  "timestamp": "2026-01-01T10:00:00Z",
  "path": "/api/v1/organizations/not-a-uuid"
}
```

Expected statuses: 200 for successful reads, including empty pages; 400 for malformed UUID or rejected query values; 404 for missing/inactive resource IDs or missing parent IDs; 401/403 are not expected for these public GETs. Generic unexpected failures map to 500 without internal exception details.

## 4. Endpoint contracts

No endpoint has a request body. Each list endpoint returns HTTP 200 and `ApiResponse<PageResponse<...>>`, using the existing `OrganizationResponse`, `FacilityResponse`, or `DepartmentResponse` for that route. Each detail endpoint returns HTTP 200 and `ApiResponse<...>` using the corresponding existing response DTO. The route-to-DTO mapping is Organization → `OrganizationResponse`, Facility → `FacilityResponse`, and Department → `DepartmentResponse`; no `DiscoveryItem` response DTO is used or introduced. All use JSON and the shared envelopes above.

### Organization

#### `GET /api/v1/organizations`

- **Existing/new:** Existing public route; proposed to extend with search.
- **Purpose:** Page active Organizations and optionally find by name.
- **Authentication:** Public; no role or tenant scope. USER, SYSTEM ADMIN, ORGANIZATION ADMIN, and FACILITY ADMIN see the same public selection.
- **Path parameters:** None.
- **Proposed query parameters:** `page` (default 0), `size` (default 20, max 100), `sort` (client values `name,asc` or `name,desc`; default `name,asc`), `keyword` (optional name substring).
- **Headers/body:** `Accept: application/json` optional; optional Bearer header; no body.
- **Response:** HTTP 200; success page envelope with the existing `OrganizationResponse` fields unchanged. Empty match returns the same envelope with `content: []`.
- **Validation/errors:** Invalid numeric values, negative page, size outside 1–100, unsupported sort, or keyword longer than 150 characters return 400. No matching active record is not an error for a list. A list endpoint does not receive an ID and therefore has no ID-specific 404.
- **Pagination/sorting:** Shared rules above; database pagination, with stable `id` tie-break.
- **Security/tenant implications:** Current reads use `OrganizationResponse` and are not filtered by actor scope. Write methods remain protected. The DTO currently includes email/phone; continued public exposure is undecided.
- **Repository/query behavior proposed:** Filter `status=ACTIVE`; optional trimmed, case-insensitive/accent-sensitive literal substring match against the name; escape `%` and `_`; use a pageable query. Preserve `OrganizationResponse` mapping.

#### `GET /api/v1/organizations/{id}`

- **Existing/new:** Existing route. The Java path variable is named `id`; contract documentation may call it `organizationId` without changing the URL.
- **Purpose:** Read one active Organization.
- **Authentication:** Public; same behavior for all caller types.
- **Path parameters:** `id` UUID.
- **Query parameters:** None.
- **Headers/body:** Same shared GET headers; no body.
- **Response:** HTTP 200; existing `ApiResponse<OrganizationResponse>` with every current field unchanged.
- **Validation/errors:** Malformed UUID => 400; missing or inactive ID => 404 with the shared error envelope.
- **Pagination/sorting:** Not applicable.
- **Security/tenant implications:** Current `OrganizationResponse` includes email, phone, status, and timestamps. Whether email/phone should remain public is undecided; this observed DTO shape is not a privacy approval.
- **Repository/query behavior:** Current implementation uses the existing response DTO and requires the Organization to be active. At the Phase 3A baseline, the service loaded by ID and checked status there.

### Facility

#### `GET /api/v1/facilities`

- **Existing/new:** Existing public route; propose search filters.
- **Purpose:** Page active Facilities, with optional name/address search.
- **Authentication:** Public; same selection independent of role/scope.
- **Path parameters:** None.
- **Proposed query parameters:** Shared `page`, `size`, `sort`; optional `keyword` for facility name; optional `address` for address substring.
- **Headers/body:** Shared GET headers; no body.
- **Response:** HTTP 200; page envelope containing existing `FacilityResponse` items with every current field unchanged.
- **Validation/errors:** Shared query validation; keyword max 150 and address max 500 characters after trimming; empty result is 200 with an empty content list.
- **Pagination/sorting:** Shared pageable rules.
- **Security/tenant implications:** Only active Facilities in an active Organization hierarchy are returned. The current `FacilityResponse` includes email/phone; whether to continue exposing those fields publicly is undecided.
- **Repository/query behavior proposed:** Require Facility and its Organization parent ACTIVE, then apply optional status/search predicates in the database; project/map the Organization UUID without loading full Organization objects. Name/address and multiple filters combine with AND. No arbitrary sort expressions.

#### `GET /api/v1/facilities/{id}`

- **Existing/new:** Existing route; Java path variable is `id`.
- **Purpose:** Read one active Facility.
- **Authentication:** Public.
- **Path parameters:** `id` UUID.
- **Query parameters:** None.
- **Headers/body:** Shared GET headers; no body.
- **Response:** HTTP 200; existing detail envelope with `FacilityResponse` fields unchanged.
- **Validation/errors:** Malformed UUID => 400; missing/inactive Facility or inactive Organization ancestor => 404.
- **Pagination/sorting:** Not applicable.
- **Security/tenant implications:** Current `FacilityResponse` includes email, phone, status, and timestamps. Whether email/phone should remain public is undecided; the observed DTO shape is not a privacy approval. Discovery results are not filtered by caller tenant scope.
- **Repository/query behavior:** Resolve active Facility by UUID and require its Organization ancestor ACTIVE; return existing DTO with parent UUID, not nested entity graph.

#### `GET /api/v1/organizations/{organizationId}/facilities`

- **Existing/new:** Existing route; no duplicate discovery route.
- **Purpose:** Page active Facilities belonging to one Organization, with optional search.
- **Authentication:** Public.
- **Path parameters:** `organizationId` UUID.
- **Proposed query parameters:** Shared `page`, `size`, `sort`; optional `keyword` and `address`.
- **Headers/body:** Shared GET headers; no body.
- **Response:** HTTP 200; page envelope with existing `FacilityResponse` fields unchanged; an active parent with no matching children returns an empty page.
- **Validation/errors:** Malformed UUID => 400; missing or inactive Organization => 404. An active Organization with no matching children is HTTP 200 with an empty page.
- **Pagination/sorting:** Shared pageable rules.
- **Security/tenant implications:** Public list only; field privacy is a separate review item and current response fields remain unchanged.
- **Repository/query behavior:** Current implementation requires an active Organization hierarchy and applies Organization ID, Facility status, and supported search filters. The Phase 3A baseline checked parent existence and active child state without checking the parent status.

### Department

#### `GET /api/v1/departments`

- **Existing/new:** Existing public route; propose optional name search.
- **Purpose:** Page active Departments across Facilities, optionally by name.
- **Authentication:** Public.
- **Path parameters:** None.
- **Proposed query parameters:** Shared `page`, `size`, `sort`; optional `keyword` for Department name.
- **Headers/body:** Shared GET headers; no body.
- **Response:** HTTP 200; page envelope with existing `DepartmentResponse` fields unchanged.
- **Validation/errors:** Shared query validation; keyword max 150 characters after trimming; empty matches return 200 with an empty list.
- **Pagination/sorting:** Shared pageable rules.
- **Security/tenant implications:** The current `DepartmentResponse` includes description, status, and timestamps; public exposure policy remains subject to review. Public list is not tenant-scoped by authenticated caller.
- **Repository/query behavior proposed:** Require Department, Facility, and Organization ancestors ACTIVE; apply an optional trimmed, case-insensitive/accent-sensitive literal name predicate and page. Escape `%` and `_`; return the Facility UUID without a per-row fetch.

#### `GET /api/v1/facilities/{facilityId}/departments`

- **Existing/new:** Existing nested route.
- **Purpose:** Page active Departments for one Facility, optionally by name.
- **Authentication:** Public.
- **Path parameters:** `facilityId` UUID.
- **Proposed query parameters:** Shared `page`, `size`, `sort`; optional `keyword`.
- **Headers/body:** Shared GET headers; no body.
- **Response:** HTTP 200; page envelope with existing `DepartmentResponse` fields unchanged; active hierarchy with no matches means empty page.
- **Validation/errors:** Malformed UUID => 400; missing/inactive Facility or inactive Organization ancestor => 404. Active parent with no matching active Departments => 200 empty page.
- **Pagination/sorting:** Shared pageable rules.
- **Security/tenant implications:** No caller tenant scope; enforce public data policy and the approved full-ancestor active rule.
- **Repository/query behavior:** Current implementation requires the Facility and its Organization to be active, then filters by Facility ID, active Department state, and supported keyword. The Phase 3A baseline checked parent existence only.

#### `GET /api/v1/departments/{id}`

- **Existing/new:** Existing route; Java path variable is `id`.
- **Purpose:** Read one active Department.
- **Authentication:** Public.
- **Path parameters:** `id` UUID.
- **Query parameters:** None.
- **Headers/body:** Shared GET headers; no body.
- **Response:** HTTP 200; existing detail envelope with `DepartmentResponse` fields unchanged.
- **Validation/errors:** Malformed UUID => 400; missing/inactive Department, Facility, or Organization ancestor => 404.
- **Pagination/sorting:** Not applicable.
- **Security/tenant implications:** Preserve the existing `description`, status, and timestamp fields. Their public exposure remains a separate privacy review item; do not infer safety from current exposure.
- **Repository/query behavior:** Current implementation requires the Department, Facility, and Organization to be active. At the Phase 3A baseline, the service checked only Department status.

## 5. Business rules

| Rule | Evidence/current behavior | Proposed contract / decision |
|---|---|---|
| Only ACTIVE records in discovery | Confirmed: existing services filter their own records by ACTIVE; ancestor status is not consistently enforced. | Return records only when the record and every ancestor are ACTIVE, for global lists, detail, and nested lists. |
| Facility must refer to an Organization | Confirmed: required JPA `ManyToOne`; create/update resolves Organization by ID. | Keep relationship ID in public response. |
| Department must refer to a Facility | Confirmed: required JPA `ManyToOne`; create/update resolves Facility by ID. | Keep relationship ID in public response. |
| Hierarchy visibility | Current scoped-list checks verify parent existence but not full ancestor status. | A record is discoverable only if it and every ancestor are ACTIVE. This applies to global lists, details, and nested lists. Missing/inactive parent => 404; active parent with no matching children => 200 empty page. |
| Existing ID is inactive | Confirmed: detail services return `ResourceNotFoundException` for inactive records. | Keep 404, indistinguishable from absent IDs; apply the same result when an ancestor is missing or inactive. |
| Search behavior | No search implementation exists. Existing uniqueness checks use case-insensitive repository methods and normalized names use `Locale.ROOT` lowercase. | Trim inputs; blank means no filter. Case-insensitive and Vietnamese accent-sensitive (`NỘI` matches `Nội`; `noi` does not). Escape `%` and `_` as literals; combine filters using AND. |
| Page defaults / limit | Confirmed controller default size 20 and application max page size 100. | Page defaults to 0 and must be >=0; size defaults to 20 and must be 1–100. Invalid values return 400, not clamped. |
| Sort behavior | Existing default sort is `name`; no client sort whitelist found. | Whitelist only `name,asc` and `name,desc`; default `name,asc`; add internal `id,asc` tie-breaker. Unsupported field/direction => 400. |
| Filter lengths | Source entity column definitions: Organization name 150; Facility name 150/address 500; Department name 150. | After trimming, maximums are Organization keyword 150; Facility keyword 150/address 500; Department keyword 150. Do not invent other limits. |
| Public response compatibility and privacy | Existing response DTOs expose status/timestamps, Organization/Facility email and phone, and Department description. | Current source behavior is known; whether email/phone should remain public is undecided. Do not treat the Phase 3B compatibility test shape as privacy approval. |

## 6. Validation and error mapping

- UUID path conversion failure is handled by `GlobalExceptionHandler.handleTypeMismatch()` as 400 with a generic format message.
- Missing IDs and inactive details are handled by `ResourceNotFoundException` as 404 with shared error envelope.
- At the Phase 3A baseline, pageable support and a configured maximum existed, but explicit invalid-page/size/sort coverage was missing from the inspected master-data tests. Current Discovery HTTP tests exercise invalid page/size/sort/filter values and the implementation rejects rather than clamps them.
- Search parameters do not exist yet. Use source-derived maximums after trimming: keyword 150 for all three resources and Facility address 500; return 400 when exceeded. Match case-insensitively but accent-sensitively, trim blanks to no filter, and escape `%`/`_`.
- Invalid JSON/body errors are not relevant because discovery is GET-only.

## 7. Security and RBAC

- `SecurityConfig` explicitly permits GET requests matching `/api/v1/organizations/**`, `/api/v1/facilities/**`, and `/api/v1/departments/**`. Existing public GET behavior is therefore compatible with anonymous discovery.
- Only GETs are public under those matchers. Write operations remain subject to authentication, controller `@PreAuthorize`, and service-level scope checks; this proposal does not weaken those checks or change RBAC.
- A new `/api/v1/discovery/**` route would **not** match the current public GET allowlist and would fall through to authenticated access. This is another reason to reuse existing paths. If a distinct route family is later approved, security matcher behavior must be explicitly reviewed and tested.
- Discovery must continue returning the existing DTOs without entity serialization or response-contract changes. Never expose password/JWT/refresh token, audit records, admin scope, or patient data.
- Existing DTO fields email, phone, status, timestamps, and description require a separate privacy review. Their current public exposure is not evidence that they are safe; do not remove or change them in Phase 3B.
- Anonymous, USER, SYSTEM ADMIN, ORGANIZATION ADMIN, and FACILITY ADMIN should receive identical discovery results for the same query. Their role/scope does not grant extra discovery visibility.
- Every record and every ancestor must be ACTIVE. Global lists filter out descendants of inactive ancestors; detail routes return 404 when the record or an ancestor is absent/inactive; nested routes return 404 for a missing/inactive parent and 200 with an empty page for an active parent with no matching active children.
- Search across all active organizations/facilities/departments is intentionally public global data and is not tenant-isolated. Confirm that this is the intended publication policy.

## 8. Search, query and database performance

### Proposed query behavior

- Use parameterized repository queries and database-side predicates; do not fetch all rows then filter/page in memory.
- Organization: mandatory `status=ACTIVE`; optional trimmed, case-insensitive and accent-sensitive literal name substring.
- Facility: require Facility and Organization ACTIVE; optional trimmed name/address substring. Nested Organization route verifies an active parent and filters by Organization ID.
- Department: require Department, Facility, and Organization ACTIVE; optional trimmed name substring. Nested Facility route verifies the full active parent hierarchy and filters by Facility ID.
- Escape `%` and `_` in search input, treat blank input as absent, and combine multiple filters with AND.
- Clients may sort only by `name,asc` or `name,desc`; default is `name,asc`. Apply `id,asc` only as an internal deterministic tie-breaker, not as a client option. Reject unsupported client sort fields/directions and invalid page/size/filter values with 400.
- Map projections or DTOs within the query/transaction. Return parent UUIDs without loading parent collections; avoid per-row queries and N+1.
- Keep page queries paired with an accurate count query. Empty pages are successful responses.

### Index evidence and recommendations

| Category | Index evidence |
|---|---|
| Declared by current entity mappings | Organization declares unique constraints on `name_normalized` and `email`; Facility declares uniqueness on `(organization, name_normalized)`; Department declares uniqueness on `(facility, name_normalized)`. PostgreSQL normally backs unique constraints with unique indexes, but the current live database index catalog was not queried for this design. |
| Not declared in inspected entities | No explicit `@Index` for `status`, Facility `address`, or Department `status`; no search-specific index declaration was found. |
| Candidate, only after query/volume review | Consider indexes that support active scoped listing and ordering, such as `(status, name_normalized, id)`, `(organization_id, status, name_normalized, id)`, and `(facility_id, status, name_normalized, id)`. Validate real query plans first; existing unique composite indexes may already cover some parent lookups. |
| Must evaluate with real data | Case-insensitive substring matching, address search, selectivity, table size, and PostgreSQL collation determine whether standard B-tree indexes help. Trigram/full-text extensions are not assumed and are outside this MVP contract without an explicit decision. |

No SQL was run and no database index/schema change is requested here.

## 9. Package architecture proposal

Keep the existing Organization, Facility, and Department controllers/services as owners of their existing routes. Do not create a parallel `/discovery/**` controller or a façade solely for these same operations.

- Reuse existing entities, repositories, controllers, services, and response DTOs; do not duplicate them.
- Add only necessary repository/query/service changes for database-side search, filtering, full-ancestor active checks, validation, and stable pagination.
- Preserve one-way dependencies between the existing feature modules and avoid cross-module cycles.
- Continue mapping to the existing response DTOs; do not serialize entities.
- Keep service reads `@Transactional(readOnly = true)`.

## 10. Postman contract proposal

Create `postman/QUEUECARE-Hospital-Discovery.postman_collection.json` only in a later implementation phase. Proposed folders:

1. `Organization` — active list, keyword search, detail, unknown/inactive UUID.
2. `Facility` — active list, keyword/address, detail, list by Organization, unknown/inactive IDs and parent status.
3. `Department` — active list, keyword, detail, list by Facility, unknown/inactive IDs and parent status.
4. `Pagination and sorting` — first/next/out-of-range page, size 1/default/100/101, ascending/descending name, unsupported sort.
5. `Public access and privacy` — anonymous access and no forbidden/internal fields.

Suggested environment variables for the new collection only: `baseUrl`, `activeOrganizationId`, `inactiveOrganizationId`, `activeFacilityId`, `inactiveFacilityId`, `activeDepartmentId`, `inactiveDepartmentId`, `keyword`, `address`, `page`, `size`, and `sort`. Seeded UUIDs must refer to isolated synthetic test fixtures. The collection needs no authentication tokens or passwords for discovery GETs. Existing collections remain unchanged.

## 11. Remaining verification notes

- **Privacy review remains separate:** decide whether current email, phone, status, timestamps, and Department description exposure is appropriate for public clients. Phase 3B preserves these fields unchanged; this contract does not certify their safety.
- **Database behavior verification:** the approved accent-sensitive search and literal wildcard behavior must be verified independently on H2 and PostgreSQL. H2 results are not PostgreSQL evidence. Do not add accent-insensitive extensions or collation changes in this phase.
- **Historical source limitation (Phase 3A baseline, 2026-12-17):** discovery keyword/address filters and full active-ancestor checks were absent at that time. They were implemented later; see the current-status section above. PostgreSQL behavior remains unverified.
- **Authentication-filter characterization:** the approved public-read contract covers anonymous requests and authenticated roles. Handling of malformed/expired Bearer credentials on otherwise-public GETs is not specified here; characterize current filter behavior without changing public routes or authorization policy.
- The Phase 3A design checklist below records decisions made for that bounded proposal; it does not close the current privacy, facility-write-scope, inactive-parent creation, PostgreSQL schema, deployment, or Patient Pageable questions listed above.

## 12. Phase 3A design acceptance checklist (historical)

This checklist records acceptance of the original design artifact; it is not a checklist for current implementation, privacy approval, or runtime verification.

- [x] Source inventory read and current master-data routes identified.
- [x] No duplicate `/discovery/**` routes proposed.
- [x] Public access verified against current `SecurityConfig`.
- [x] Phase 3A source behavior separated from the Phase 3B historical design target.
- [x] JSON response and error examples use existing common envelopes.
- [x] Search/sort/pagination and privacy implications documented.
- [x] PostgreSQL integration, entity mapping, and Postman assets reviewed without accessing database or running collections.
- [x] Approved compatibility, hierarchy, search, pagination/sorting, and architecture decisions incorporated.

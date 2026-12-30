# QUEUECARE Discovery Public API Contract

**Status:** Draft for Product Owner review. Existing Facility routes below are as-built. All Facility Service and Patient Doctor endpoints in this document are **PROPOSED** and are not implemented or approved for runtime use.  
**Scope:** Facility, Facility Service, and Doctor Discovery only. Booking, Patient Appointments, Dashboard, and G1–G12 are outside this contract.

## 1. Contract principles

1. Reuse the existing Facility GET endpoints; do not create duplicate `/discovery/**` routes.
2. Do not expose or proxy an Admin endpoint/BFF route to Patient.
3. Keep the existing Facility success/error contracts unchanged. New endpoints use `ApiResponse`; use the existing `PageResponse` only if exposing its totals is approved. The Backend `ApiErrorResponse` envelope is not changed by this proposal.
4. Do not serialize JPA entities or reuse Admin/Doctor Self DTOs for public responses.
5. All new route and field behavior remains PROPOSED until the access, privacy, pricing, assignment, and query decisions in the [Decision Register](QUEUECARE_DISCOVERY_DECISION_REGISTER.md) are approved.
6. Do not return or filter by Service Specialty. Although a `ServiceSpecialty` entity/repository exists, source has no management API/service establishing authoritative links. Doctor–Specialty is a separate relation and is also omitted from this initial public DTO.

## 2. Shared success, pagination, and error formats

### Existing envelope

Success uses `ApiResponse<T>` with `success`, `message`, `data`, and `timestamp`. Existing Facility list routes use the `PageResponse<T>` shape below. Proposed new routes may use it only if public totals are approved; otherwise a count-free page response must be specified before contract freeze:

```json
{
  "success": true,
  "message": "OK",
  "data": {
    "content": [],
    "page": 0,
    "size": 20,
    "totalElements": 0,
    "totalPages": 0
  },
  "timestamp": "2026-12-29T00:00:00Z"
}
```

For existing Facility routes, page defaults/ranges and name sort are as-built and detailed in [Hospital Discovery API Contract](QUEUECARE_HOSPITAL_DISCOVERY_API_CONTRACT.md). For new endpoints, parity values (`page=0`, `size=20`, `size` 1–100, name ascending by default, stable ID tie-break) are **proposed only** and require approval.

### Existing error envelope

```json
{
  "success": false,
  "message": "Dữ liệu gửi lên không hợp lệ",
  "data": null,
  "errors": [{"field": "query", "message": "Giá trị không hợp lệ"}],
  "timestamp": "2026-12-29T00:00:00Z",
  "path": "/api/v1/facilities/11111111-1111-1111-1111-111111111111/services"
}
```

HTTP status is carried by the response, not an `httpStatus` JSON property. Proposed mapping:

| HTTP | Use |
|---|---|
| 400 | Malformed UUID, invalid/repeated query value, invalid page/size/sort, request validation. |
| 401 | Required authentication absent/invalid, only if ROLE_USER access is selected. |
| 403 | Authenticated caller lacks the approved role. |
| 404 | Proposed only for a missing/inactive/non-discoverable path Facility or Organization. A no-match Doctor search is an empty page, not a Doctor 404. Filter-resource miss semantics remain pending. |
| 409 | Not normally applicable to read-only GET. Existing handler supports conflicts if a read consistency rule explicitly requires it. |
| 422 | Not in source convention; exclude. |
| 500 | Generic existing error envelope without internal exception details. |

Examples below use the unchanged Backend envelope. These are contract examples, not runtime results:

```json
{
  "success": false,
  "message": "Yêu cầu xác thực",
  "data": null,
  "errors": [],
  "timestamp": "2026-12-29T00:00:00Z",
  "path": "/api/v1/facilities/11111111-1111-1111-1111-111111111111/services"
}
```

The same shape is used for 403 and 404 with their corresponding message/path. A malformed query uses HTTP 400 and a field error such as `{"field":"query","message":"Giá trị không hợp lệ"}`. The BFF currently normalizes rather than fully forwards `timestamp` and `path`; see §7.

## 3. Facility Discovery — existing routes

All three routes are **EXISTING** and GET `permitAll` in `SecurityConfig`. The current response is `FacilityResponse`; this audit does not authorize changing its JSON shape.

### 3.1 `GET /api/v1/facilities`

| Contract item | As-built |
|---|---|
| Purpose | List searchable, discoverable Facilities. |
| Authentication / authorization | Anonymous allowed; authenticated callers receive the same public representation. No AdminScope filtering on this read. |
| Path parameters / body | None / no body. |
| Request DTO | None; GET has no request body. |
| Query | `keyword` (name), `address`, `page`, `size`, `sort`. Search/filter and paging rules are implemented/documented in the existing Hospital Discovery contract. No status parameter. |
| Response | `ApiResponse<PageResponse<FacilityResponse>>`. |
| `FacilityResponse` fields | `id: UUID` required/non-null; `organizationId: UUID` required/non-null; `name: String` required/non-null; `address: String` required/non-null; `email: String` nullable; `phone: String` nullable; `status: RecordStatus` required/non-null; `createdAt: Instant` required/non-null; `updatedAt: Instant` required/non-null. |
| Visibility | Facility and owning Organization must be ACTIVE. |
| Empty result | 200 with empty `content` and page metadata. |
| Errors | 400 invalid query; 200 empty page for no matches; 500 generic. 401/403 are not expected for this public GET. |
| Query expectations | Database-side predicates and count/page behavior are already implemented. |
| Test cases | Anonymous and authenticated parity; ACTIVE Facility under ACTIVE Organization; inactive Facility/Organization excluded; keyword/address filters; first/empty/out-of-range pages; invalid/repeated scalar inputs; exact DTO fields. Contact-field privacy remains a separate decision. |

The existing DTO exposes `email` and `phone`; their continued public exposure is unresolved. Do not interpret compatibility as privacy approval.

### 3.2 `GET /api/v1/facilities/{id}`

| Contract item | As-built |
|---|---|
| Purpose | Read one discoverable Facility. |
| Authentication / authorization | Anonymous allowed; no tenant-specific fields. |
| Path | `id: UUID`, required. No query/body. |
| Request DTO | None; GET has no request body. |
| Response | `ApiResponse<FacilityResponse>` with the same fields/types as §3.1. |
| Visibility | Facility and owning Organization must be ACTIVE. |
| Empty/missing | Missing, inactive, or non-discoverable record returns 404 in the existing envelope. |
| Errors | Malformed UUID 400; absent/inactive 404; generic 500. |
| Test cases | Active detail succeeds; inactive/missing Facility or inactive Organization returns indistinguishable 404; malformed UUID returns 400; verify exact field set and note current email/phone exposure. |

### 3.3 `GET /api/v1/organizations/{organizationId}/facilities`

| Contract item | As-built |
|---|---|
| Purpose | List discoverable Facilities within one Organization. |
| Authentication / authorization | Anonymous allowed; not AdminScope-filtered. |
| Path | `organizationId: UUID`, required. |
| Request DTO | None; GET has no request body. |
| Query | Same as §3.1. |
| Response | `ApiResponse<PageResponse<FacilityResponse>>`. |
| Visibility | Organization and returned Facilities must be ACTIVE. |
| Empty/missing | Missing/inactive Organization 404; active Organization with no matches 200 empty page. |
| Errors | Malformed UUID/query 400; missing/inactive parent 404; generic 500. |
| Test cases | Active parent with matches; active parent with no matches; inactive/missing parent; combined keyword/address filters; paging/sort; malformed parent UUID. |

Repository/query conditions and detailed examples remain documented in [QUEUECARE_HOSPITAL_DISCOVERY_API_CONTRACT.md](QUEUECARE_HOSPITAL_DISCOVERY_API_CONTRACT.md); that document also records unresolved Facility contact-field privacy.

## 4. Facility Service Discovery — proposed endpoint

### 4.1 `GET /api/v1/facilities/{facilityId}/services` — **PROPOSED**

No public mapping exists at this path today. It must not be confused with `GET /api/v1/admin/facilities/{facilityId}/services`, which is an Admin-only management API returning `FacilityServiceResponse`.

| Contract item | Proposed behavior / approval status |
|---|---|
| Purpose | Page active service offerings linked to one discoverable Facility. |
| Method / URL | `GET /api/v1/facilities/{facilityId}/services` (**PROPOSED**). |
| Authentication | **PENDING:** anonymous vs ROLE_USER. Do not infer this from the existing broad Facility GET matcher. |
| Authorization | **PENDING (D-06, D-32, D-33):** if anonymous is approved, no role; if ROLE_USER is approved, enforce ROLE_USER explicitly. Decide mixed-role behavior, whether login changes access to an otherwise public endpoint, and treatment of ROLE_DOCTOR/ROLE_ADMIN callers; no role-priority rule is assumed. |
| Path | `facilityId: UUID`, required. Resolve Facility and its Organization server-side. |
| Request DTO | None; GET has no request body. |
| Query | Proposed: `keyword`, `page`, `size`, `sort`. Do not accept `status`, `serviceId`, `specialtyId`, Organization IDs, price, or currency from the client. `departmentId` is not supported by this link model. |
| Search | **PENDING:** whether keyword matches code, name, or both; normalization, maximum, wildcard semantics, and repeated/unknown query handling. Candidate bounds may derive from code max 30/name max 150; no new limit is approved. |
| Pagination | Candidate parity with current Facility Discovery: zero-based `page`, default 0; `size` default 20, maximum 100. These values are **PENDING**, not defaults approved for this new API. `PageResponse` necessarily returns `totalElements` and `totalPages`; use it only if count disclosure is approved. Otherwise a count-free response contract must be separately decided. |
| Sorting | Candidate external syntax `sort=name,asc` or `sort=name,desc`, default ascending, with server-only `id,asc` tie-break. Exact allowlist and default are **PENDING**. Reject arbitrary entity-property sorting; repository must map only the approved public sort key. |
| Response | Proposed `ApiResponse<PageResponse<FacilityServiceDiscoveryItem>>`, conditional on approval to expose page totals. `PageResponse` fields are `content: array`, `page: integer`, `size: integer`, `totalElements: integer`, `totalPages: integer`; all are present in the existing source DTO. Never return `FacilityServiceResponse` or entity objects. |
| Empty/missing | Proposed: missing/inactive Facility or inactive Organization hierarchy => indistinguishable 404; discoverable Facility with no matching public offerings => 200 empty page. Confirm with PO. A valid UUID for a nonexistent service filter is not a parent-resource 404; filter semantics remain **PENDING**. |
| Query expectation | Candidate source predicates: Facility and Organization ACTIVE (consistent with existing Facility Discovery), FacilityService ACTIVE, MedicalService ACTIVE. The last two visibility rules for this new endpoint are **PENDING**. Join the link and parents in the database before filtering/counting; do not query all Admin rows then filter in memory. |
| Error status | 400 malformed UUID/query; 401/403 depend on access decision; 404 only for unavailable path Facility/hierarchy under the proposed indistinguishable rule; 500 generic. No 409/422 is expected for read-only GET. |
| Test cases | Anonymous/ROLE_USER/ROLE_DOCTOR/ROLE_ADMIN behavior per approved matrix; Admin endpoint remains a separate API; missing/inactive Facility and Organization; each active-chain status; discoverable parent with empty results; search/filter/page/sort boundaries; no unapproved Specialty, status, internal IDs, price, or count leakage. |

#### Proposed query details requiring explicit decisions

| Parameter | Candidate shape | Still pending |
|---|---|---|
| `keyword` | Optional string; candidate search on service code and name. | Which fields; max length; trim/blank behavior; case and diacritic sensitivity; escaping of `%`, `_`, and `\`; unknown/repeated-value handling. Existing helper behavior is precedent only. |
| `page` | Optional integer, candidate zero-based, default 0. | Base/default and invalid-value behavior for this API. |
| `size` | Optional integer, candidate default 20 and range 1–100. | Default and maximum. |
| `sort` | Optional string; candidate exact values `name,asc` and `name,desc`. | Allowed keys/directions and default. `id,asc` is only a candidate server tie-break, not a client key. |
| Other filters | No `status`, `specialtyId`, `serviceId`, price, currency, or Organization filter in the current proposal. | Whether unknown parameters reject or are ignored; do not add filters without approval. |

#### Proposed `FacilityServiceDiscoveryItem`

`Required/nullable` below describes the proposed JSON shape; field exposure is independently **PENDING** unless explicitly marked INTERNAL/omitted. `BigDecimal` is serialized as a JSON decimal number, not a binary floating-point contract.

| Field | Type | Required / nullable | Source support and decision |
|---|---|---|---|
| `serviceCode` | string | Required, non-null | Source MedicalService code, max 30. Public exposure PENDING. |
| `name` | string | Required, non-null | Source MedicalService name, max 150. Public exposure PENDING. |
| `description` | string | Optional, nullable | Source max 500; public exposure PENDING. |
| `durationMinutes` | integer | Optional, nullable | Source nullable field; positive validation exists on the admin request. Public exposure PENDING. |
| `facilityPrice` | decimal | Optional, nullable | Source FacilityService `price` override; public price exposure PENDING. |
| `basePrice` | decimal | Optional, nullable | Source MedicalService catalog price; public price exposure PENDING. |

No `effectivePrice` field is proposed as finalized: source exposes the override and base price separately and does not define fallback/precedence. No currency field exists in source. PO must define whether prices are public, how to select the displayed final amount, and currency semantics before consumers can treat any amount as the final charge.

Do **not** include FacilityService internal UUID, MedicalService internal UUID, status, created/updated timestamps, admin audit metadata, `specialtyId`, or `specialties` in this DTO. `PageResponse.totalElements` and `totalPages` reveal public offering counts; count disclosure is PENDING. Do not implement this PageResponse shape until that decision is resolved.

## 5. Doctor Discovery — proposed endpoint

### 5.1 `GET /api/v1/facilities/{facilityId}/doctors` — **PROPOSED**

No Patient/public Doctor endpoint or safe public DTO exists today. The Facility-scoped path is a proposal, not an approved route. It avoids an unscoped global Doctor listing and uses the source DoctorFacility relationship for context.

| Contract item | Proposed behavior / approval status |
|---|---|
| Purpose | Page Doctors discoverable in the path Facility. |
| Method / URL | `GET /api/v1/facilities/{facilityId}/doctors` (**PROPOSED**). |
| Authentication | **PENDING:** anonymous vs ROLE_USER. |
| Authorization | **PENDING (D-06, D-32, D-33):** if ROLE_USER is selected, explicitly enforce it. If anonymous is selected, explicitly approve that data policy. Decide mixed-role and authenticated ROLE_DOCTOR/ROLE_ADMIN behavior; no role-priority rule is assumed. Existing `/api/v1/facilities/**` GET matcher currently permits anonymous; a new nested method would inherit that unless explicitly protected. |
| Path | `facilityId: UUID`, required. Facility and Organization must be resolved from storage. |
| Request DTO | None; GET has no request body. |
| Query | Candidate: `keyword`, `departmentId`, `serviceCode`, `page`, `size`, `sort`. Department/Service filters are **PENDING**; no `specialtyId`. Never accept `doctorId` as an authorization claim. |
| Search | **PENDING:** candidate `keyword` searches `fullName` only. Exact max length, trim/blank behavior, case/diacritic behavior, literal wildcard escaping, repeated scalar and unknown-parameter behavior require approval. |
| Pagination | Candidate zero-based `page` default 0; `size` default 20/max 100. These values are **PENDING**. Existing `PageResponse` includes `totalElements` and `totalPages`; use only if public counts are approved, otherwise decide a count-free shape. |
| Sorting | Candidate exact external values `sort=fullName,asc` or `sort=fullName,desc`, default ascending, server-only `id,asc` tie-break. The allowed key/direction/default are **PENDING**. Reject arbitrary entity properties; `fullName` must be explicitly mapped by a new query, not passed unchecked to Spring Data. |
| Response | Proposed `ApiResponse<PageResponse<DoctorDiscoveryItem>>`, conditional on public count approval. `PageResponse` contains `content`, `page`, `size`, `totalElements`, and `totalPages`. Do not reuse `DoctorResponse`, `DoctorFacilityResponse`, or self DTOs. |
| Empty/missing | Proposed: discoverable Facility with no qualifying Doctors => 200 empty page; missing/inactive Facility or Organization => indistinguishable 404. A valid but missing/out-of-Facility Department or Service filter is **PENDING** (400 vs 404 vs empty result); it is not a Doctor detail 404. |
| Query expectation | Candidate source predicates: active Doctor, active/current DoctorFacility assignment, active Facility/Organization/Department, Department belonging to the Facility. All candidate visibility/date rules are **PENDING**. If an approved service filter is used, require active DoctorService, FacilityService, MedicalService and qualifying DoctorFacility at the same Facility. |
| Errors | 400 malformed UUID/query; 401/403 depend on access decision; 404 for unavailable path Facility/hierarchy only under the proposed rule; 500 generic. No 409/422 is expected for read-only GET. |

#### Proposed query details requiring explicit decisions

| Parameter | Candidate shape | Still pending |
|---|---|---|
| `keyword` | Optional string; candidate full-name search only. | Exact field(s); max length; trim/blank behavior; case and diacritic sensitivity; escaping of `%`, `_`, and `\`; unknown/repeated-value handling. Admin keyword behavior is not this public contract. |
| `departmentId` | Optional UUID. | Whether to support; malformed UUID is a candidate 400; valid but missing/inactive/out-of-Facility semantics (400/404/empty). |
| `serviceCode` | Optional service code string, not an arbitrary entity property or client-supplied price. | Whether to support; max length, normalization, and unavailable/inactive/out-of-Facility semantics. |
| `page`, `size` | Candidate zero-based page/default 0; size default 20/max 100. | All base/default/maximum values. |
| `sort` | Candidate exact values `fullName,asc` / `fullName,desc`; ID ascending is server-only tie-break. | Allowlist, default, and tie-break approval. No arbitrary entity property is accepted. |

#### Proposed `DoctorDiscoveryItem`

| Field | Type | Required / nullable | Decision |
|---|---|---|---|
| `id` | UUID | Required, non-null | Public identifier decision PENDING. |
| `fullName` | string | Required, non-null | Public display decision PENDING. |
| `qualification` | string | Optional, nullable | Public disclosure PENDING. |
| `experienceYears` | integer | Optional, nullable | Public disclosure PENDING. |
| `avatarUrl` | string/URI | Optional, nullable | Explicitly PENDING. |
| `biography` | string | Optional, nullable | Explicitly PENDING. |
| `departments` | array of `{id: UUID, name: string}` | Required, non-null, one or more for a returned facility-scoped Doctor | Relationship is supported through DoctorFacility; public identifiers/names and assignment visibility PENDING. |

If Product Owner does not approve Department disclosure, remove the field and still use the assignment relationship only for approved filtering/visibility.

`DoctorFacility.startDate` and `endDate` are `LocalDate`; create validation only rejects an end date earlier than the start date. Source does not define whether either boundary is inclusive, which date/timezone determines a currently valid assignment, or the rule for an open-ended end date. Do not infer date semantics from storage type.

#### Doctor endpoint test cases

- Anonymous and ROLE_USER access exactly match the approved policy; Doctor/Admin roles do not receive extra public fields.
- Patient request to existing Admin Doctor routes remains denied.
- Inactive Doctor, inactive Facility/Organization/Department, inactive assignment, invalid parent relationship, and out-of-date assignment follow the final approved visibility rule.
- Facility with no qualifying Doctor returns an empty 200 page; malformed Facility/Department/service filters return the approved 400/404.
- Search, each approved filter, repeated scalar query, page/size/sort bounds, deterministic order, and count are checked at repository and HTTP layers.
- JSON field-set tests assert nullability and forbid `email`, `phone`, `dateOfBirth`, account/authentication data, `doctorCode`, license number, AdminScope, and internal notes.

Never include Doctor `email`, `phone`, `dateOfBirth`, `gender`, `accountId`, account/authentication fields, `doctorCode`, `licenseNumber`, `status`, `createdAt`, `updatedAt`, AdminScope, or internal notes in the Patient Discovery DTO. Also exclude specialties and service arrays from this initial DTO pending their separate public-field decisions. The source has a managed Doctor–Specialty relation, but it does not make the unrelated Service–Specialty links authoritative.

No Doctor detail endpoint is proposed in this contract. Whether Patient needs a detail endpoint is PENDING; do not silently add one.

## 6. Public data allowlist

“PUBLIC” here means the field is already used by the existing anonymous Facility/Department discovery contract; it is not blanket approval to add that field to a new DTO. Every new Facility Service/Doctor response field remains subject to the decision register.

| Resource / field | Classification | Treatment |
|---|---|---|
| Facility `id`, `name`, `address` | PUBLIC (existing discovery representation) | Existing endpoint only; candidate for public use. |
| Facility `organizationId` | INTERNAL / unnecessary for new patient DTO | Present in current FacilityResponse; do not add to new service/doctor DTO without approval. |
| Facility `email`, `phone` | CHƯA XÁC ĐỊNH (contact data; already exposed by existing DTO) | Existing exposure is not approval; privacy decision needed. |
| Facility `status`, `createdAt`, `updatedAt` | INTERNAL | Used for filtering/audit; omit from new public DTO. |
| Facility Service internal `id`, `facilityId`, `serviceId` | INTERNAL | Do not return in public service item; Facility context is in path. |
| MedicalService internal `id` | INTERNAL | Do not return in the new Facility Service DTO. |
| Medical Service `code`, `name` | CHƯA XÁC ĐỊNH | Candidate public display/search fields; approve before publication. |
| Medical Service `description`, `durationMinutes` | CHƯA XÁC ĐỊNH | Explicitly pending public disclosure. |
| FacilityService `price`, MedicalService `basePrice` | CHƯA XÁC ĐỊNH | Public price and effective-price policy pending; no currency in source. |
| FacilityService/MedicalService `status`, timestamps | INTERNAL | Filter server-side; do not return in new public DTO. |
| `ServiceSpecialty` association / specialty IDs | CHƯA XÁC ĐỊNH | Relation lacks management service/API; excluded from public filtering and DTO. |
| Doctor `id`, `fullName` | CHƯA XÁC ĐỊNH | Candidate identity/display fields; approval required. |
| Doctor `qualification`, `experienceYears` | CHƯA XÁC ĐỊNH | Candidate professional profile fields; approval required. |
| Doctor `avatarUrl`, `biography` | CHƯA XÁC ĐỊNH | Explicitly pending per requirements. |
| Doctor `email` | SENSITIVE | Exclude from Patient DTO. |
| Doctor `phone` | SENSITIVE | Exclude from Patient DTO. |
| Doctor `dateOfBirth` | SENSITIVE | Exclude from Patient DTO. |
| Doctor `gender` | SENSITIVE | Exclude from Patient DTO. |
| Doctor `accountId`, Account/role/credentials/token data | SENSITIVE | Never return in discovery. |
| Doctor `doctorCode` | INTERNAL | Exclude from Patient DTO. |
| Doctor `licenseNumber` | SENSITIVE | Exclude from Patient DTO. |
| Doctor status, timestamps, AdminScope, audit/internal notes | INTERNAL | Filter/authorize server-side; never serialize. |
| Doctor–Specialty `specialtyId`, code, name, primary flag | CHƯA XÁC ĐỊNH | Relation is managed separately from ServiceSpecialty; omit from first proposed DTO. |
| Department `id`, `name` | PUBLIC (existing discovery representation) | Existing endpoint; use in new Doctor DTO only after assignment/public-data decision. |
| Department `facilityId` | INTERNAL | Not needed in the Doctor DTO; Facility context is in the path. |
| Department `description` | CHƯA XÁC ĐỊNH | Existing DTO includes it; do not include in new Doctor DTO without explicit approval. |
| Department status, timestamps | INTERNAL | Use status for filtering only; omit lifecycle/audit timestamps. |
| DoctorFacility assignment status, start/end dates, assignment ID | INTERNAL | Use only for approved server-side validity checks; do not serialize in Patient DTO. |

## 7. BFF contract

These are **PROPOSED** routes; no Frontend changes are made by this task.

| Browser → Next.js BFF | Next.js BFF → Backend | Policy |
|---|---|---|
| `GET /api/facilities` | Existing `GET /api/v1/facilities` | Existing implementation; browser does not call Backend directly. |
| `GET /api/facilities/{facilityId}/services` | Proposed `GET /api/v1/facilities/{facilityId}/services` | New route; do not call `/api/admin/facilities/.../services`. Validate UUID and allowlist approved query parameters. |
| `GET /api/facilities/{facilityId}/doctors` | Proposed `GET /api/v1/facilities/{facilityId}/doctors` | New route; do not call `/api/admin/doctors`. Validate UUID and approved query allowlist. |

The existing generic `GET /api/v1/services` is not a substitute for Facility Service Discovery. Its `SecurityConfig` and OpenAPI classifications disagree; D-30 is a **TECHNICAL OWNER ACTION** in `PENDING TECHNICAL VERIFICATION`, not a Product Owner policy approval and not resolved by this proposal.

Implementation requirements:

- Browser communicates only with same-origin Next.js BFF. JWT must remain server-side. The Backend base URL is intended to remain server-only, but the current `NEXT_PUBLIC_API_BASE_URL` setting requires bundle-boundary verification before asserting this; see D-31.
- Read the access token only from the existing HTTP-only cookie. Never return it in a body, header readable to browser JavaScript, or log.
- For anonymous policy, do not require a token. For ROLE_USER policy, check the current active account and apply the approved role-combination rule in BFF and Backend; `.authenticated()` or cookie presence alone is insufficient. Because Backend authorities contain every assigned role, `hasAuthority("ROLE_USER")` alone does not mean an account has only ROLE_USER. Do not treat it as an exclusive-role check.
- **Account-state and multi-role policy is PENDING (D-32/D-33):** decide whether `ROLE_USER` + `ROLE_DOCTOR` qualifies as Patient access, how `ROLE_ADMIN` combined with another role is treated, whether login changes access to an otherwise public route, and whether any role has precedence. Also decide anonymous behavior and access for `INACTIVE`, `LOCKED`, or `PENDING_VERIFICATION` accounts, including an inactive account presenting a token to a public endpoint. Do not select a dominant role or infer policy from cookie/token presence.
- Source currently stores a role set and maps every role to an authority. Its JWT filter installs a principal only for an `ACTIVE` account; other statuses do not authenticate through that filter, and the filter continues the chain. For a route configured `permitAll`, this source behavior does not itself require an active account. These are source facts, not an approved policy or runtime result. If ROLE_USER is selected, require an ACTIVE authenticated account before granting access; the final response status for inactive/locked/pending accounts must follow the approved contract.
- Backend and BFF must apply the same approved role-combination and account-state rules. Current Admin/Doctor BFF helpers are scoped to their existing routes and do not establish the policy for new Patient Discovery routes.
- Use the public `backendRequest` path, not `adminBackendRequest`. That helper intentionally requires ROLE_ADMIN and AdminScope.
- Validate path IDs, query name allowlist, scalar multiplicity, and approved bounds in BFF; do not forward arbitrary query parameters. Backend must independently validate the same contract.
- Backend `ApiErrorResponse` is `{success, message, data, errors, timestamp, path}`; `errors` contains `{field, message}` items. Current BFF `backendErrorResponse` preserves HTTP status, message, and mapped field errors, but returns only `{success, message, data, errors}` and drops `timestamp`/`path`; network failures become a 502 with a BFF-generated message. The BFF contract decision (preserve the complete Backend envelope vs explicitly normalize) is **PENDING**. Do not change the Backend envelope, claim the BFF forwards it unchanged, or turn errors into success-shaped responses.
- Current `backend-client.ts` reads `NEXT_PUBLIC_API_BASE_URL`. Inspected calls originate from Next.js route handlers, but the `NEXT_PUBLIC_` prefix is a configuration caveat; verify the Backend URL is not bundled into browser code before claiming it is undisclosed.
- The new BFF and Backend access policy must match. A Backend ROLE_USER requirement must be explicitly enforced at both layers. The broad Backend GET matcher for `/api/v1/facilities/**` currently permits anonymous access, so new nested routes must not inherit anonymous access accidentally if ROLE_USER is approved. OpenAPI security metadata must match final `SecurityConfig` and method-level authorization.

## 8. Required approval before implementation

The public contract is not implementation-ready until the PENDING items in [Decision Register](QUEUECARE_DISCOVERY_DECISION_REGISTER.md) are decided or explicitly deferred. In particular, decide access mode, public Doctor profile fields, price/count exposure, assignment validity, filters, and query defaults. G1–G12 remain outside this contract.


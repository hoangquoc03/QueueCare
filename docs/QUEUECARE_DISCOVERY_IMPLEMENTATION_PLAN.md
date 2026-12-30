# QUEUECARE Discovery Implementation Plan

**Status:** Planning only; no implementation authorized. Proposed endpoints and all unresolved policies remain pending Product Owner/security/API-owner approval.  
**Scope:** Preserve existing Facility Discovery response and route behavior. The two new routes below are proposals only. Booking, Patient Appointments, Dashboard, and G1–G12 are explicitly out of scope.

## 0. As-built baseline and implementation gate

| Route / behavior | Current status | Plan treatment |
|---|---|---|
| `GET /api/v1/facilities`, `GET /api/v1/facilities/{id}`, `GET /api/v1/organizations/{organizationId}/facilities` | Existing anonymous GETs; `FacilityResponse` includes nullable email/phone plus current other fields. Facility and Organization active visibility and existing query behavior are implemented. | Retain response JSON and routes. Do not interpret contact fields as approved public disclosure. Any privacy/compatibility change needs a separate approved contract. |
| `GET /api/v1/facilities/{facilityId}/services` | NOT FOUND in Backend source. | Proposed only; do not code until endpoint, auth matrix, data allowlist, active-state policy, price/count semantics, query behavior, and error mapping are approved. Never route through `/api/v1/admin/facilities/.../services`. |
| `GET /api/v1/facilities/{facilityId}/doctors` | NOT FOUND in Backend source. | Proposed only; do not code until endpoint, auth matrix, public fields, assignment date/status rules, filters, pagination, sorting, and error behavior are approved. Never route through `/api/v1/admin/doctors` or Doctor Self APIs. |
| `GET /api/v1/services` | Existing generic Medical Service catalog; authenticated by `SecurityConfig`, while `OpenApiConfiguration` currently documents it as public. It does not expose Facility offerings. | Do not treat as the proposed Patient Facility Service endpoint. Track the existing OpenAPI/security discrepancy separately; do not silently change it in this phase. |

No source or API implementation is authorized by this document. The build gate is: obtain explicit approval or deferral for every policy needed by a selected endpoint—including mixed-role precedence and account-state behavior—update/freeze the contract, complete relevant Technical Owner Actions D-30/D-31 with evidence, then receive separate implementation authorization. A status of READY FOR PRODUCT OWNER APPROVAL is not implementation approval.

## 1. Implementation order and gates

1. Obtain owner decisions in [Discovery Decision Register](QUEUECARE_DISCOVERY_DECISION_REGISTER.md).
2. Freeze the public response allowlists, access mode, query semantics, active-chain predicates, and price/assignment policy in [Discovery Public API Contract](QUEUECARE_DISCOVERY_PUBLIC_API_CONTRACT.md).
3. If separately approved for implementation, implement Facility Service Discovery using existing FacilityService/MedicalService relations; do not add `specialtyId` or ServiceSpecialty output.
4. If separately approved for implementation, implement Facility-scoped Doctor Discovery using DoctorFacility and only the approved DoctorService/Department filters.
5. Add separate BFF routes, matching the approved Backend access matrix; never route Patient traffic through Admin BFF.
6. Run the approved unit/integration/security tests and relevant Frontend validation only after implementation is separately authorized. API runtime tests require an explicitly approved isolated environment and are not part of this review.

## 2. Proposed source files

Names below are planning candidates, not an authorization to create them.

### Backend

| Area | Candidate files | Purpose |
|---|---|---|
| Facility Discovery | Existing `facility/controller/FacilityController.java`, `facility/service/FacilityService.java`, `facility/repository/FacilityRepository.java` | Preserve existing routes. No Facility route changes are required by the current source audit; only address an approved privacy/API evolution separately. |
| Facility Service Discovery | New `facilityservice/controller/FacilityServiceDiscoveryController.java`, `facilityservice/service/FacilityServiceDiscoveryService.java`, `facilityservice/dto/FacilityServiceDiscoveryItem.java`; database-side query/projection in `facilityservice/repository/FacilityServiceRepository.java` or a narrowly scoped repository | Proposed only. Add a scoped read after approval. Reuse mapped associations and shared infrastructure. Do not change `FacilityServiceController`, its Admin route, request DTO, or `FacilityServiceResponse`. |
| Doctor Discovery | New `doctor/controller/DoctorDiscoveryController.java`, `doctor/service/DoctorDiscoveryService.java`, `doctor/dto/DoctorDiscoveryItem.java`; database-side query/projection in `doctor/repository/DoctorRepository.java` or a narrowly scoped repository | Proposed only. Add approved fields and assignment/date predicates. Do not change Admin Doctor or Doctor Self DTOs/routes. |
| Security/OpenAPI | `identity/security/SecurityConfig.java`, `common/openapi/OpenApiConfiguration.java`, and possibly method-level security annotations | Only after the access matrix is approved. The current broad GET `/api/v1/facilities/**` matcher permits anonymous access. If ROLE_USER is approved, add an explicit narrower authorization rule before the broad permit matcher (or prove an equivalent arrangement) so anonymous gets 401 and authenticated unauthorized roles get 403; do not rely on `.authenticated()` alone. OpenAPI must match the final rules. |
| Error mapping | Existing `common/exception/GlobalExceptionHandler.java` | Reuse current 400/404/etc. envelope. Do not introduce 422 without a separate approved convention. |

No new entity or migration is currently identified as necessary for read-only discovery using existing relationships. This is not a permanent schema decision: revisit only if the approved contract requires persisted data (for example currency, effective-dated pricing, public profile metadata, or assignment semantics). Do not create or run a migration without separate approval.

### Frontend BFF

| Candidate route | Backend target | Requirements |
|---|---|---|
| New `frontend/src/app/api/facilities/[id]/services/route.ts` | Proposed `GET /api/v1/facilities/{facilityId}/services` | Add only after approval. Validate UUID and approved query allowlist; use `backendRequest`, not `adminBackendRequest`; handle cookie/account/role only as selected by the approved access matrix. |
| New `frontend/src/app/api/facilities/[id]/doctors/route.ts` | Proposed `GET /api/v1/facilities/{facilityId}/doctors` | Add only after approval. Same public BFF boundary and validation; no call to `/api/v1/admin/doctors`. |
| Existing `frontend/src/app/api/facilities/route.ts`, `frontend/src/app/api/facilities/[id]/route.ts` | Existing Facility endpoints | Preserve current behavior; do not change DTOs under this documentation-only approval. |
| Existing `frontend/src/app/api/admin/facilities/[id]/services/route.ts`, `frontend/src/app/api/admin/doctors/route.ts` | Existing Admin endpoints | Keep management-only; do not reuse for Patient. |

## 3. Security and BFF design gates

- Enforce the approved anonymous/ROLE_USER policy in Backend and BFF; cookie presence is not authorization.
- Define behavior for anonymous, ROLE_USER, ROLE_DOCTOR, and ROLE_ADMIN callers. For ROLE_USER, the Backend must explicitly enforce the approved role-combination rule rather than rely only on `.authenticated()`. Since the principal maps all account roles to authorities, `hasAuthority("ROLE_USER")` alone is not an exclusive-role check. The BFF must check the current active account and apply that same approved rule. Ensure the broad facility matcher cannot make an approved ROLE_USER endpoint anonymous.
- Decide and implement no role precedence by assumption: account role combinations (including USER+DOCTOR and ADMIN+another role), whether login changes public-route access, and state handling for `INACTIVE`, `LOCKED`, and `PENDING_VERIFICATION` accounts must be approved first. Current Backend authentication installs a principal only for `ACTIVE`; the BFF must enforce the same approved rule, not add or omit checks independently. For a public route, explicitly decide how an inactive account with a supplied token is handled.
- For anonymous, ensure the security matcher, method security, and OpenAPI security metadata agree.
- Do not let nested routes inherit broad `permitAll` accidentally. Both proposed routes match the current Facility GET wildcard.
- Admin routes remain authenticated `ROLE_ADMIN` with AdminScope; no client-supplied Facility/Doctor ID may expand those scopes.
- BFF must keep JWT server-side, validate path/query values, allowlist query names, and avoid mock defaults. Verify the current `NEXT_PUBLIC_API_BASE_URL` is not embedded in browser output before claiming the Backend URL is undisclosed.
- Backend `ApiErrorResponse` includes `success`, `message`, `data`, `errors`, `timestamp`, and `path`. Current BFF preserves status/message/field errors but drops `timestamp`/`path`; the preserve-vs-normalize choice remains pending and must be documented/tested without changing the Backend envelope.
- `backend-client.ts` uses `NEXT_PUBLIC_API_BASE_URL`; verify build/import boundaries keep any Backend URL out of browser bundles, or move to a server-only configuration in a separately approved implementation.
- OpenAPI security metadata must match `SecurityConfig` and method-level authorization. Current `/api/v1/services` metadata is inconsistent with its filter-chain authentication requirement; resolve/document that separately if that endpoint is included in Patient flows.
- D-30 and D-31 are **TECHNICAL OWNER ACTIONS**, not Product Owner business decisions. Both remain `PENDING TECHNICAL VERIFICATION`; do not mark complete without the evidence specified in the Decision Register. D-30 must be resolved or formally tracked before relying on the generic Services OpenAPI contract. D-31 bundle inspection is required before claiming the Backend URL is not exposed to browsers.

## 4. Test plan (not executed)

| Layer | Planned cases |
|---|---|
| Unit/service | Approved active-state chain; Doctor and assignment status/date/Facility/Department rules (including date boundaries/timezone); approved Department/Service filters; stable pagination and totals only if authorized. |
| Repository/integration | H2 fixtures; SQL-side filter/count/paging; empty page; inactive/missing Facility equivalence; no cross-Facility assignment leakage; no N+1 or in-memory pagination. PostgreSQL-specific behavior requires a separate approved test DB and is not inferred from H2. |
| Security | Anonymous/ROLE_USER/ROLE_DOCTOR/ROLE_ADMIN behavior per final matrix; multi-role combinations and login/public-route behavior; ACTIVE/INACTIVE/LOCKED/PENDING_VERIFICATION account cases; explicit 401/403 behavior if ROLE_USER chosen; Backend/BFF parity; AdminScope must not affect public fields/results; prevent Patient access to Admin APIs; protect nested Facility routes before broad `permitAll`; OpenAPI parity. |
| Privacy/contract | Exact JSON field set and nullability; forbid Doctor email/phone/dateOfBirth/account/auth/license/notes; do not return Admin DTOs, status/audit metadata, ServiceSpecialty, unapproved prices/currency, or extra fields. |
| Query validation | Invalid/malformed UUID; repeated/unknown scalar; approved page/size/sort bounds and allowlist; filter miss semantics; keyword fields/limits/trim/case/diacritic/wildcard rules; assignment date/timezone boundaries. |
| BFF | Same-origin route only; cookie forwarded server-side only when required; no JWT in response/logs; query allowlist and UUID validation; approved normalized/preserved error shape and status; verify Backend URL bundle boundary; Admin BFF not called. |
| Runtime API | Not run by this plan. Only execute after implementation and explicit approval of an isolated Backend environment; never use production data. |

## 5. Risks and dependencies

- Existing MedicalService source has no Organization/category/currency relation despite the older design-only Service Catalog proposal; the implementation must follow actual source and approved product decisions, not that proposed schema.
- FacilityService and MedicalService store two separate price values without a public effective-price rule or currency. Public price rendering is blocked pending a decision.
- ServiceSpecialty is represented by an entity/repository but has no management API/service; it is excluded from this phase.
- Doctor–Department exists only through DoctorFacility; assignment date/status and ancestor visibility need an approved public-validity policy.
- Current `DoctorResponse` contains sensitive fields and cannot be returned as-is.
- Current OpenAPI public classification for generic services/specialties disagrees with SecurityConfig; docs and runtime security must not be conflated.
- No database migration is planned for read-only discovery using existing relationships; this remains conditional on the final contract and query/index review.

**Stop condition:** Do not start coding until the owner approves the public contract and resolves or explicitly defers every decision required by the chosen fields and authorization policy.


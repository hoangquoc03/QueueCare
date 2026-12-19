# QUEUECARE Hospital Discovery Test Plan

**Status:** Historical Phase 3A design plan. Tests were added in later phases; this file remains the original coverage plan and is not evidence that every planned case has been implemented or executed.

## Current implementation and test status (2026-12-19)

- All eight listed public Discovery GET routes are implemented. H2-backed MockMvc tests cover all eight routes, anonymous/authenticated parity, hierarchy visibility, supported filters, pagination/sorting, and selected invalid inputs.
- The test plan below remains broader than the implemented test set. In particular, it does not establish that every proposed edge case, malformed/expired Bearer behavior, or every Postman scenario has been executed. Postman collections were not run.
- Latest full Gradle suite: **149 total, 147 passed, 0 failed, 2 skipped**. The JWT environment-binding test and the opt-in PostgreSQL persistence test were skipped. No PostgreSQL verification is claimed.
- Response-field assertions protect the currently observed DTO shape; they do not decide whether public email/phone exposure is acceptable. That privacy question remains open.
- Runtime OpenAPI JSON and Swagger UI have not been verified. See the [current Discovery API contract](QUEUECARE_HOSPITAL_DISCOVERY_API_CONTRACT.md) for the as-built summary and outstanding decisions.

## 1. Test strategy and current baseline

Use the existing Gradle/JUnit 5/Spring Boot Test/MockMvc patterns, isolated H2 persistence tests, direct service tests with mocks, and the existing Postman collections as structural prior art. PostgreSQL-specific behavior must be tested separately using a dedicated test database; H2 results must not be reported as PostgreSQL verification.

Existing directly relevant tests inspected:

- `src/test/java/org/example/queuecarebackend/organization/OrganizationServiceTest.java`
- `src/test/java/org/example/queuecarebackend/facility/FacilityServiceTest.java`
- `src/test/java/org/example/queuecarebackend/department/DepartmentServiceTest.java`
- `src/test/java/org/example/queuecarebackend/web/MasterDataControllerTest.java`
- `src/test/java/org/example/queuecarebackend/identity/SecurityExceptionHandlingTest.java`

Current source has focused service tests for create/missing-parent cases and standalone controller tests for selected create/validation paths. It does not establish public list/detail visibility, inactive parent behavior, search, pagination/sort whitelist, or all-role discovery access.

## 2. Test fixture model

Use unique synthetic fixture data in an isolated H2 test context:

- Two ACTIVE Organizations with distinguishable names and one INACTIVE Organization.
- At least two ACTIVE Facilities under the first active Organization, another active Facility under the second, and one INACTIVE Facility.
- At least two ACTIVE Departments under an active Facility and one INACTIVE Department.
- An ACTIVE Facility under the INACTIVE Organization, an ACTIVE Department under that Facility, and an ACTIVE Department under the INACTIVE Facility.
- Names and addresses with mixed case, Vietnamese diacritics, spaces, shared prefixes, literal `%` and `_`, and lengths at/over source-derived limits.

Fixtures must be created by repositories within tests. Never use configured bootstrap/system-admin production accounts or a live database.

## 3. RBAC/public-access matrix

All eight routes below are existing public GET routes. Execute every route anonymously, then execute the same read cases as USER, SYSTEM ADMIN, ORGANIZATION ADMIN, and FACILITY ADMIN. All five caller categories must receive identical rows, statuses, and response fields for the same query. Only records whose complete ancestor hierarchy is ACTIVE are visible.

| Caller | Organization list/detail | Facility list/detail/by organization | Department list/detail/by facility | Expected scope |
|---|---|---|---|---|
| Anonymous | Allowed | Allowed | Allowed | Same ACTIVE dataset with every ancestor ACTIVE. |
| USER | Allowed | Allowed | Allowed | No account-owner or tenant filtering for public discovery. |
| SYSTEM ADMIN | Allowed | Allowed | Allowed | No broader discovery field set than anonymous. |
| ORGANIZATION ADMIN | Allowed | Allowed | Allowed | Admin scope must not alter public results or reveal management-only data. |
| FACILITY ADMIN | Allowed | Allowed | Allowed | Facility scope must not alter public results or reveal management-only data. |

For each caller, assert HTTP 200 on every applicable list and detail route with valid active fixtures; assert equivalent returned rows and all existing response fields for the same query. Test anonymous POST/PUT/PATCH/DELETE master-data requests remain denied. Do not change or weaken existing admin write checks.

### Eight routes to exercise anonymously

1. `GET /api/v1/organizations`
2. `GET /api/v1/organizations/{id}`
3. `GET /api/v1/facilities`
4. `GET /api/v1/facilities/{id}`
5. `GET /api/v1/organizations/{organizationId}/facilities`
6. `GET /api/v1/departments`
7. `GET /api/v1/facilities/{facilityId}/departments`
8. `GET /api/v1/departments/{id}`

## 4. API behavior matrix

| Area | Positive cases | Negative/boundary cases |
|---|---|---|
| Organization | Anonymous active list/detail; `keyword`; page through multiple results. | Missing/inactive UUID 404; malformed UUID 400; blank keyword is no filter; no match returns empty 200 page. |
| Facility | Anonymous global list/detail; name keyword; address filter; list under active Organization; paging/sort. | Missing/inactive Facility or Organization 404; malformed IDs 400; descendants of inactive Organization excluded globally; invalid sort/page/size/filter length 400. |
| Department | Anonymous global list/detail; name keyword; nested list under active Facility; paging/sort. | Missing/inactive Department, Facility, or Organization ancestor 404 on detail/nested parent; descendants of inactive ancestors excluded globally; invalid IDs/parameters 400. |
| Response compatibility/privacy | Compare responses with the DTO shape present when the test was authored, including Organization/Facility email and phone. This is a regression observation, not approval of continued public contact-field exposure. | Assert no password/hash, JWT, refresh token, audit fields, admin scope, or patient data. Resolve public contact-field policy separately before treating it as a long-term contract. |

## 5. Relationship and status cases

These tests implement the approved rule: a record is discoverable only when it and every ancestor are ACTIVE. This applies to global lists, detail routes, and nested lists.

1. Active Organization with active and inactive Facilities: only active Facilities appear.
2. Active Facility with active and inactive Departments: only active Departments appear.
3. Inactive Organization with active Facility and Department descendants: exclude descendants from all global lists; Facility and Department detail return 404.
4. Inactive Organization ID on the nested Organization-to-Facility route returns 404.
5. Active Organization with no matching Facilities returns 200 with an empty page.
6. Inactive Facility with an active Department child: exclude the Department from the global list and Department detail returns 404; nested Facility-to-Department route returns 404 for the inactive Facility.
7. Active Facility under an inactive Organization: nested Facility-to-Department route returns 404 because an ancestor is inactive.
8. Active parent hierarchy with no matching child Departments returns 200 with an empty page.
9. Missing parent IDs return 404; do not leak child counts or internal relationship details.
10. Inactive detail IDs and nonexistent detail IDs both return 404.

## 6. Pagination, search and sorting

### Pagination

- Repeated `page` or `size` values return 400, including repeated identical values. Repeated `sort` values return 400.
- Default request returns `page=0`, `size=20`, name ascending.
- `page=0&size=1` returns one item and correct totals.
- Later page returns non-overlapping items for stable ordering.
- Page beyond the last page returns HTTP 200 with empty content and accurate metadata.
- Test `size=100` accepted and `size=101` rejected with 400; values must never be silently clamped.
- Test `size=0`, negative size, negative page, and nonnumeric page/size; expect 400.
- Verify `PageResponse` values `page`, `size`, `totalElements`, and `totalPages` match filtered results, not unfiltered table counts.

### Search

- Repeated applicable `keyword` or `address` values return 400. Unknown query parameters are ignored and produce the same result as a request without them.
- Search is applied before pagination and total count.
- Mixed case matches; matching is Vietnamese accent-sensitive: `NỘI` matches `Nội`, while `noi` does not match `Nội`.
- Search ignores leading/trailing whitespace. Null, empty, and whitespace-only inputs mean no keyword/address filter.
- Test partial names and Facility addresses; `%` and `_` must match literally rather than act as SQL wildcard operators.
- Test multiple Facility filters together and assert they combine with AND.
- Test keyword maximum 150 after trimming on all resources; Facility address maximum 500; one character over the applicable maximum returns 400.
- Do not assume PostgreSQL accent/collation behavior from H2. Any Unicode normalization beyond the explicit case-insensitive/accent-sensitive behavior is not introduced in this phase.

### Sorting

- Default order is `name ASC`, with deterministic ID tie-break for equal names.
- Explicit `sort=name,asc` and `sort=name,desc` return expected order.
- Clients may request only `name,asc` or `name,desc`; unsupported fields (for example status, email, or arbitrary JPA internals) return 400 before query execution.
- Invalid direction returns 400.
- Default is `name,asc`. Client sorting accepts only `name,asc` or `name,desc`; unsupported fields or directions return 400. Internal `id,asc` is not client-selectable and is used only as a deterministic tie-breaker.

## 7. Security and leakage tests

- For anonymous POST/PUT/PATCH/DELETE attempts, assert the request is denied and persisted synthetic fixtures/counts remain unchanged; use valid, changed request bodies for PUT/PATCH.
- Assert exact JSON field names and sets, JSON types, representative values and parent IDs, enum/timestamp serialization, and existing nullable-field behavior for both details and collection items.

- `SecurityExceptionHandlingTest`/MockMvc style: no Authorization header is enough for all eight existing GET routes.
- Send a valid token for each authenticated caller category and prove the same existing response fields and result rows are returned as anonymously.
- Characterize existing behavior for malformed/expired Bearer headers on public GETs; this is a source/security-filter verification note, not a change to the anonymous public-read contract.
- Verify all write routes stay protected. Anonymous POST/PUT/PATCH/DELETE must not become public as a side effect of GET matchers.
- Verify the currently implemented response fields and prohibited internal/security fields. The presence of Organization/Facility email or phone in the current response is not a decision that those fields should remain public.
- Verify no `security_audit_records`, account, role, JWT, refresh-token, or patient data is included in discovery JSON.
- Confirm path/query values in errors are sanitized according to the existing error envelope and no SQL/JPA internals escape.

## 8. Test layers

### Unit/service tests

- ACTIVE filters include all ancestors for all three global list types.
- Search and parent filters combine correctly; wildcard metacharacters are escaped.
- Missing/inactive detail or ancestor maps to `ResourceNotFoundException`.
- Nested routes reject missing/inactive parents; an active parent with no matching child returns an empty page.
- Sort whitelist rejects unsupported property/direction; invalid page/size do not clamp.
- Blank keyword/address normalization follows the contract; source-derived limits are enforced.
- Every existing DTO field and its JSON name, type, and meaning remains unchanged.

### Repository/persistence tests (H2)

- Search, count, filter, pagination, sorting, and complete ancestor-status queries return correct rows.
- Assert count query matches content filter.
- Ensure projections do not trigger per-row parent selects where query instrumentation is available.
- Validate declared relationship mapping and empty-result behavior.
- H2 results test application logic only, not PostgreSQL collation, query plans, or locking.

### API integration tests (MockMvc + H2)

- Exercise all eight existing GET routes anonymously (list, detail, and nested routes for Organization, Facility, and Department).
- Check exact success/error envelopes, status codes, UUID conversion, pagination, search, sorting, response compatibility, and prohibited sensitive/internal fields.
- Test each role with authenticated synthetic accounts; confirm no role-based field/result differences.
- Verify inactive/missing resource equivalence, global-list ancestor filtering, detail ancestor 404s, and nested parent behavior.

### PostgreSQL verification (separate, opt-in)

- Use a dedicated test database and the source’s explicit `DB_URL` gate for `PostgreSqlPersistenceIntegrationTest`; the current gate is `@EnabledIfEnvironmentVariable(named = "DB_URL", matches = "jdbc:postgresql:.+")`.
- Configure the actual datasource URL separately; `DB_URL` is only the test activation condition.
- Do not connect this suite to a database with user/patient data.
- Separately verify PostgreSQL case-insensitive but accent-sensitive search (`NỘI` matches `Nội`; `noi` does not), literal `%`/`_` behavior, and query plans before any index decision.
- Report PostgreSQL test results separately from H2; do not infer them from H2 or claim PostgreSQL verification from the default Gradle test run.

## 9. Postman test plan

Proposed file for a later implementation phase: `postman/QUEUECARE-Hospital-Discovery.postman_collection.json`. Do not modify the existing collections in this design phase.

### Folder layout

- `Organization`
  - Anonymous `GET /api/v1/organizations` and `GET /api/v1/organizations/{id}`.
  - ACTIVE keyword match, blank keyword, and no-match empty page.
  - Missing, inactive, and invalid UUID detail.
- `Facility`
  - Anonymous `GET /api/v1/facilities`, `GET /api/v1/facilities/{id}`, and `GET /api/v1/organizations/{organizationId}/facilities`.
  - Name/address search, AND filters, and literal wildcard characters.
  - Missing/inactive resource or Organization parent; active parent with no matches returns empty page.
- `Department`
  - Anonymous `GET /api/v1/departments`, `GET /api/v1/facilities/{facilityId}/departments`, and `GET /api/v1/departments/{id}`.
  - Name search and no-match empty page.
  - Missing/inactive Department, Facility, or Organization ancestor; active parent with no matches returns empty page.
- `Pagination and sorting`
  - Default, page size 1, last/empty page, size 100/101, invalid page/size, `name,asc`/`name,desc`, invalid sort.
- `Privacy and access`
  - No-token requests for all eight routes and identical reads for USER, SYSTEM ADMIN, ORGANIZATION ADMIN, and FACILITY ADMIN.
  - Assert the current response DTO shape and absence of forbidden security/internal fields. Contact-field publication remains subject to a separate privacy decision.
  - Anonymous write requests remain denied.

### Environment variables

Use only a dedicated test environment with `baseUrl`, active/inactive Organization/Facility/Department fixture UUIDs, search values, and `page`, `size`, `sort`. No passwords or tokens are required for anonymous discovery. If role parity is tested, obtain tokens from a separate controlled synthetic-account setup; never put real credentials or tokens in the collection.

### Postman assertions

- Expected status and `success` value for every request.
- Success uses `data.content` and pagination keys for list calls; detail uses one `data` item.
- Every returned list item and all fixture ancestors are ACTIVE; response-schema assertions cover the current fields, including status and contact/description/timestamp fields. This compatibility check does not settle whether contact fields should remain public.
- Keyword/filter results match seeded fixture identifiers only.
- Error responses use the common envelope; inactive and missing details both return 404.
- Invalid UUID and invalid query values follow the approved 400 behavior.
- No password/hash, JWT, refresh token, audit, admin-scope, or patient fields appear. Current Organization/Facility response DTOs include email/phone and Department includes description; public exposure of contact information remains a separate unresolved privacy decision.
- Collection remains read-only against the API: it does not create, update, deactivate, or delete master data.

## 10. Original Phase 3A design acceptance checklist (historical)

The unchecked items below were the acceptance criteria for the original proposed test plan. They are retained as history and must not be interpreted as the current implementation/test status summarized above.

- [x] Approved business decisions in the API contract are resolved; privacy review remains a separate follow-up.
- [ ] Existing route paths are reused; no duplicate route mappings are introduced.
- [ ] Anonymous and all four authenticated roles pass the same public-read policy.
- [ ] Active filtering and full-ancestor visibility are enforced at query time.
- [ ] Error, search, pagination, sorting, and privacy assertions pass at service and API layers.
- [ ] Postman collection runs only against isolated synthetic fixtures and includes all three resource folders.
- [ ] H2 and PostgreSQL results are reported separately; PostgreSQL is not marked verified without a successful dedicated-database run.
- [ ] No changes to existing write authorization/RBAC behavior.

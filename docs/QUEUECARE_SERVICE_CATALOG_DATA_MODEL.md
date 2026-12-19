# QUEUECARE Service Catalog Data Model

**Phase:** 4.2 — design only
**Status:** Proposed schema; no entities or migrations are created.
**Scope:** ServiceCategory, MedicalService, FacilityService and the Department association. Existing Organization, Facility and Department remain authoritative and are not duplicated.

## Existing persistence references

- UUID identity and audit timestamps: [AuditableEntity.java](../src/main/java/org/example/queuecarebackend/common/persistence/AuditableEntity.java)
- Status enum: [RecordStatus.java](../src/main/java/org/example/queuecarebackend/common/persistence/RecordStatus.java)
- Organization/Facility/Department relationships and uniqueness patterns: [Organization.java](../src/main/java/org/example/queuecarebackend/organization/entity/Organization.java), [Facility.java](../src/main/java/org/example/queuecarebackend/facility/entity/Facility.java), [Department.java](../src/main/java/org/example/queuecarebackend/department/entity/Department.java)
- Existing audit record shape: [AuditRecord.java](../src/main/java/org/example/queuecarebackend/identity/entity/AuditRecord.java)

## 1. Decision labels

- **APPROVED**: explicit owner decision in the Phase 4.2 request.
- **PENDING OWNER APPROVAL**: recommendation for review only; not an implementation rule.
- Column length and numeric precision marked provisional must be resolved before schema creation.

## 2. Approved constraints

- Organization owns service definitions; a definition is not available at any Facility without an explicit offering.
- A Facility override uses the same currency as its Organization-level base price.
- Currency defaults to VND, is stored as ISO 4217, and money uses `BigDecimal`.
- Service code is required, normalized by trim + uppercase, and unique within its Organization at database level.
- Service names may duplicate; do not create a service-name unique constraint.
- An inactive category suppresses public discovery of associated services without cascading status to Service or FacilityService.
- Public discovery requires Organization, Facility, Category, MedicalService and FacilityService all active; Department discovery additionally requires a valid active Department/Facility relation.
- Never duplicate Organization, Facility or Department data in the Service Catalog.

## 3. Relationship overview

```text
Organization 1 ─── * ServiceCategory
Organization 1 ─── * MedicalService
ServiceCategory 1 ─── * MedicalService
Organization 1 ─── * Facility
Facility 1 ─── * FacilityService
MedicalService 1 ─── * FacilityService
FacilityService * ─── * Department (through facility_service_departments)
```

The `FacilityServiceDepartment` link table is appropriate because an offering can be limited to multiple Departments. Do not serialize a list of IDs into a string/JSON/database array column. The mapping is current availability, not a historical record; parent offering updates replace it transactionally. If each Department assignment later needs its own status, audit history or effective dates, promote the link to a separately audited entity in a new approved design.

## 4. Entity definitions

All primary entities use UUID IDs with the existing `GenerationType.UUID` convention, `created_at` and `updated_at` as UTC `Instant` values via `AuditableEntity`, and `RecordStatus` persisted as strings. No database or JPA cascade delete is permitted.

`@Version` is recommended below, but is **PENDING OWNER APPROVAL**. If approved, expose its value through an ETag or equivalent precondition for administrative updates; otherwise omit it and do not claim lost-update protection.

### 4.1 `ServiceCategory` — `service_categories`

| Column | Java type | Nullability/default | Constraint/index |
|---|---|---|---|
| `id` | `UUID` | PK, generated | Primary key |
| `organization_id` | `UUID` relationship to Organization | NOT NULL | FK to `organizations.id`, delete restricted |
| `name` | `String` | NOT NULL | Proposed `VARCHAR(150)`; `@NotBlank`; trimmed |
| `name_normalized` | `String` | NOT NULL | Proposed `VARCHAR(150)`; `trim().toLowerCase(Locale.ROOT)` |
| `description` | `String` | Nullable | Proposed `VARCHAR(500)`; length/requiredness pending |
| `status` | `RecordStatus` | NOT NULL; application default `ACTIVE` | `VARCHAR(16)`; values `ACTIVE`, `INACTIVE` |
| `created_at` | `Instant` | NOT NULL, immutable | Inherited from `AuditableEntity` |
| `updated_at` | `Instant` | NOT NULL | Inherited from `AuditableEntity` |
| `version` | `long` | NOT NULL; initial 0 | `@Version`; **PENDING OWNER APPROVAL** |

**Constraints and indexes**

- `UNIQUE (id, organization_id)` supports composite parent references.
- Recommended `UNIQUE (organization_id, name_normalized)` is **PENDING OWNER APPROVAL**; duplicate category names have not been explicitly decided.
- Index `(organization_id, status, name_normalized)` for scoped administration and status filtering. If the unique constraint is approved, verify whether its index already covers this query before adding a redundant index.
- Index `(organization_id, status)` if query plans show it is needed.
- Check `status IN ('ACTIVE', 'INACTIVE')`.
- Category updates/status changes do not cascade to MedicalService or FacilityService.

### 4.2 `MedicalService` — `medical_services`

| Column | Java type | Nullability/default | Constraint/index |
|---|---|---|---|
| `id` | `UUID` | PK, generated | Primary key |
| `organization_id` | `UUID` relationship to Organization | NOT NULL | FK to `organizations.id`, delete restricted |
| `category_id` | `UUID` relationship to ServiceCategory | NOT NULL | Composite FK `(category_id, organization_id)` to category `(id, organization_id)` |
| `service_code` | `String` | NOT NULL | Trim + uppercase before persistence; proposed `VARCHAR(50)` and proposed ASCII code pattern are **PENDING OWNER APPROVAL** |
| `name` | `String` | NOT NULL | Proposed `VARCHAR(150)`; required/nonblank |
| `name_normalized` | `String` | NOT NULL | Proposed `VARCHAR(150)`; normalized for searching, not unique |
| `description` | `String` | Nullable | Proposed `VARCHAR(1000)`; length/requiredness pending |
| `base_price` | `BigDecimal` | Nullable in recommended MVP | `NUMERIC(p,s)`; nonnegative when set; precision/scale and requiredness pending |
| `currency_code` | `String` | NOT NULL; application default `VND` | ISO 4217 alpha code, exactly 3 characters; `CHAR(3)` or `VARCHAR(3)` |
| `status` | `RecordStatus` | NOT NULL; application default `ACTIVE` | `VARCHAR(16)`; values `ACTIVE`, `INACTIVE` |
| `created_at` | `Instant` | NOT NULL, immutable | Inherited audit timestamp |
| `updated_at` | `Instant` | NOT NULL | Inherited audit timestamp |
| `version` | `long` | NOT NULL; initial 0 | `@Version`; **PENDING OWNER APPROVAL** |

**Constraints and indexes**

- **APPROVED:** `UNIQUE (organization_id, service_code)`. The application must normalize before checking; the database unique constraint handles concurrent duplicate creation. Do not rely on a pre-insert existence check alone.
- `UNIQUE (id, organization_id)` supports FacilityService composite integrity.
- **APPROVED:** no unique constraint on `name` or `name_normalized`.
- Index `(organization_id, status, category_id, name_normalized)` for administration and public lookup.
- Index `(organization_id, status, name)` or a database-appropriate search index only if production query evidence justifies it; do not add full-text infrastructure in this phase.
- Currency ISO membership is application validation; do not encode a hardcoded currency list or VND business policy in a database check constraint.
- Check `status IN ('ACTIVE', 'INACTIVE')`.
- Check `base_price IS NULL OR base_price >= 0`. Exact SQL numeric precision/scale is blocked pending owner approval.

### 4.3 `FacilityService` — `facility_services`

One row means one explicit offer of one organization-owned MedicalService at one Facility. It does not imply other Facility availability.

| Column | Java type | Nullability/default | Constraint/index |
|---|---|---|---|
| `id` | `UUID` | PK, generated | Primary key |
| `organization_id` | `UUID` | NOT NULL, derived from resolved parents | Redundant integrity column used in composite foreign keys; never client-authoritative |
| `facility_id` | `UUID` relationship to Facility | NOT NULL | Composite FK `(facility_id, organization_id)` to Facility `(id, organization_id)` |
| `service_id` | `UUID` relationship to MedicalService | NOT NULL | Composite FK `(service_id, organization_id)` to MedicalService `(id, organization_id)` |
| `price_override` | `BigDecimal` | Nullable | `NUMERIC(p,s)`; nonnegative; same currency as Service by construction because no currency column is stored here |
| `availability_scope` | `AvailabilityScope` | NOT NULL; no implicit default proposed | Proposed enum `FACILITY`, `DEPARTMENTS`; **PENDING OWNER APPROVAL** |
| `status` | `RecordStatus` | NOT NULL; application default `ACTIVE` | `VARCHAR(16)`; values `ACTIVE`, `INACTIVE` |
| `created_at` | `Instant` | NOT NULL, immutable | Inherited audit timestamp |
| `updated_at` | `Instant` | NOT NULL | Inherited audit timestamp |
| `version` | `long` | NOT NULL; initial 0 | `@Version`; **PENDING OWNER APPROVAL** |

**Constraints and indexes**

- `UNIQUE (facility_id, service_id)` prevents duplicate offerings for a Facility/Service pair.
- `UNIQUE (id, facility_id)` is required as a composite-FK target for Department links.
- Add `UNIQUE (id, organization_id)` on `facilities` as the composite-FK target. This does not change Facility identity or duplicate Facility data.
- Composite foreign keys make it impossible to pair a Facility with a service owned by another Organization, even when the request passes individually valid IDs.
- Index `(organization_id, facility_id, status)`.
- Index `(facility_id, status, service_id)` for Facility discovery; check whether the uniqueness index already satisfies the access path.
- Index `(service_id, facility_id)` for reverse service-offering lookup if required by query plans.
- Check `status IN ('ACTIVE', 'INACTIVE')`.
- Check `availability_scope IN ('FACILITY', 'DEPARTMENTS')` if that enum is approved.
- Check `price_override IS NULL OR price_override >= 0`.
- No `currency_code` is stored for the override; it inherits `MedicalService.currency_code`, preserving the approved same-currency rule without a second value that could disagree.
- Override of a missing base price is **PENDING OWNER APPROVAL**; recommended MVP validation rejects it.

### 4.4 Department association — `facility_service_departments`

This is a relational association table, not a denormalized array. A composite primary key is sufficient while the association has no independent status, timestamps, or version.

| Column | Java type | Nullability/default | Constraint/index |
|---|---|---|---|
| `facility_service_id` | `UUID` | NOT NULL | Part of PK; FK paired with `facility_id` |
| `department_id` | `UUID` | NOT NULL | Part of PK; FK paired with `facility_id` |
| `facility_id` | `UUID` | NOT NULL, derived from both parents | Integrity column for same-Facility composite FKs |

**Constraints and indexes**

- `PRIMARY KEY (facility_service_id, department_id)`.
- `FOREIGN KEY (facility_service_id, facility_id)` → `facility_services(id, facility_id)`.
- `FOREIGN KEY (department_id, facility_id)` → `departments(id, facility_id)`.
- Add/retain unique key `(id, facility_id)` on `departments` as the target of the composite FK. The existing Department UUID remains its identity; this additional key does not duplicate Department data.
- Index `(facility_service_id, facility_id)` and `(department_id, facility_id)` to support the composite foreign keys.
- Reverse index `(department_id, facility_service_id)` supports Department discovery and FK checks.
- No status field: the relationship exists or does not. Department/service/offer status controls visibility.
- **PENDING OWNER APPROVAL:** when scope is `FACILITY`, the link table must have no rows; when scope is `DEPARTMENTS`, it must have at least one row. Validate in the service transaction. A normal row-level check constraint cannot enforce a nonempty child set, and no trigger is proposed.

## 5. Cross-resource integrity rules

1. `MedicalService.organization_id` must equal the category's Organization. A composite FK enforces this, and the service validates it for a clear 404/400 response.
2. `FacilityService.organization_id` must equal both its Facility and MedicalService Organization. Composite foreign keys enforce this invariant in PostgreSQL.
3. A `FacilityServiceDepartment` row must reference a Department belonging to the same Facility as its FacilityService. Composite foreign keys enforce this invariant.
4. All path-supplied Organization, Facility, Department and Service IDs are resolved in a transaction and then checked against the caller's authorized scope. Composite FK integrity does not replace authorization.
5. Inactive Department IDs cannot be newly associated. Existing links remain stored when a Department is later inactivated; public discovery filters it out.
6. No implicit Organization-level offering is created. A public query must require an active FacilityService row.
7. Public availability is filtered by the approved complete active chain. No status update automatically changes another entity's status.

Composite unique keys/FKs may require explicit JPA join-column mappings and a migration. They are design requirements, not an instruction to create the migration in Phase 4.2.

## 6. Price model

- Use Java `BigDecimal` and PostgreSQL `NUMERIC(p,s)`, never `float`, `double`, PostgreSQL floating-point columns or binary rounding.
- Organization-level price and currency live on MedicalService. Currency is stored once as an ISO 4217 alpha code; application default is `VND`.
- Facility stores only `price_override`; effective price is `price_override` when present, otherwise `base_price`.
- Same-currency override is structurally enforced because FacilityService has no independent currency field.
- Nonnegative amount is a database check and request validation.
- `base_price` mandatory/optional, missing-base override behavior, precision/scale, rounding policy and historical effective dates are **PENDING OWNER APPROVAL**. No migration or DTO can be finalized until numeric precision/scale is selected.
- Recommended MVP: nullable base amount; null means “no published price”; override without a base amount is rejected. Public response omits/nulls price according to the final field policy. This is only a recommendation.
- Recommended future booking/order behavior: persist immutable service code/name/category and amount/currency snapshots at booking/order time. The future module must not rely on current catalog values to reconstruct historical agreements.

## 7. Status, deletion, audit and transaction behavior

### Status and lifecycle

- Use existing `RecordStatus.ACTIVE/INACTIVE` on ServiceCategory, MedicalService and FacilityService.
- **APPROVED:** category inactivation makes associated services non-public; it does not change Service or FacilityService status.
- **PENDING OWNER APPROVAL:** Organization/Facility reactivation makes still-active descendants public again. Recommendation: yes, because status was not cascaded or changed.
- **PENDING OWNER APPROVAL:** hard-delete policy. Recommendation: deactivate instead of delete; prohibit code reuse and hard deletion once any offering or future historical reference exists. No delete API is proposed.
- **PENDING OWNER APPROVAL:** category deactivation while active services exist. Recommendation: allow it without cascade; admin views continue to show current statuses, public discovery excludes affected services.

### Audit

Write operations record an audit event in the same transaction via existing `AuditService`, with actor ID, action, resource ID, Organization/Facility scope and result. Proposed actions:

- `SERVICE_CATEGORY_CREATE`, `SERVICE_CATEGORY_UPDATE`, `SERVICE_CATEGORY_STATUS_CHANGE`
- `MEDICAL_SERVICE_CREATE`, `MEDICAL_SERVICE_UPDATE`, `MEDICAL_SERVICE_STATUS_CHANGE`
- `FACILITY_SERVICE_CREATE`, `FACILITY_SERVICE_UPDATE`, `FACILITY_SERVICE_STATUS_CHANGE`
- `FACILITY_SERVICE_DEPARTMENTS_UPDATE`

Price changes are captured by the applicable update event or a dedicated `FACILITY_SERVICE_PRICE_UPDATE`. Whether old/new monetary values must be retained is **PENDING OWNER APPROVAL**. Current `AuditRecord` records action/resource/scope, not old/new field values; do not claim value-level audit without a separately approved audit-detail design. Do not place prices or sensitive data in logs.

### Transactions

- Collection/detail reads use read-only transaction semantics where current patterns permit.
- Each create/update/status operation is one transaction covering parent resolution, authorization, validation, persistence, Department link replacement and audit.
- PUT FacilityService validates all Department IDs before mutation, then updates offering and link set atomically. On any failure, neither the offering nor its links/audit event should partially persist.
- Duplicate code prechecks improve error messages; the database unique constraint remains authoritative. Map a concurrent unique violation to HTTP 409 using existing error handling.
- Audit failure rolls back the state change under the existing transaction pattern; if a different audit durability policy is desired, decide before implementation.

## 8. Concurrency strategy

**PENDING OWNER APPROVAL.**

Recommended: `@Version` on ServiceCategory, MedicalService and FacilityService plus an ETag containing the version on item admin responses. Require `If-Match` on administrative item PUT/PATCH; return 412 when the submitted version is stale. Collection rows do not carry a version; clients fetch the item before updating it. Keep the Department association update inside the FacilityService versioned transaction. A concurrent insert of the same offering/code is additionally protected by unique constraints and returns 409. The current global exception handler has no explicit 412 mapping, so that mapping must be designed if this option is approved.

Alternative: accept an `expectedVersion` DTO field and return 409 on mismatch. It is easier to document in JSON but adds a version field to every update request. Without either client precondition, `@Version` only protects overlapping transactions, not a client editing a representation fetched long before the request.

The existing entities do not establish an `@Version` convention. Verify chosen behavior in H2 tests, then test PostgreSQL concurrency and constraints in a later release phase.

## 9. Pending decisions and recommended MVP

All recommendations remain **PENDING OWNER APPROVAL**.

| Decision | Impact | Recommendation | Alternative |
|---|---|---|---|
| Separate service type | Additional controlled taxonomy | Defer; use category only | Add an enum/taxonomy if an immediate workflow needs it |
| Estimated duration | Scheduling semantics and public field | Defer | Positive integer minutes if booking needs it now |
| Description requiredness/length | Schema, DTO, public data | Nullable; provisional category 500/service 1000 chars | Owner selects requiredness and exact bounds |
| Additional clinical/operational fields | Module boundary and sensitive data | Keep catalog non-clinical | Add individually only with named consumer and privacy rationale |
| Base price required | Service availability and public price | Nullable; unpriced service is permitted | Require base price before service creation/activation |
| Decimal precision/scale and rounding | DDL and API validation | Choose bounded `NUMERIC(p,s)` after owner confirms price policy; reject excess precision | Currency-specific scales with maintained currency metadata |
| Override with missing base | Meaning of override and currency | Reject until base exists | Treat override as only effective price in base currency |
| Old/new price audit | Audit schema and data retention | Log change event, not values, until approved | Extend audit detail with protected before/after fields |
| Effective-dated pricing | Historical prices and overlap rules | Defer to booking/appointment phase | Dedicated nonoverlapping price schedule now |
| Category-name uniqueness | Duplicate presentation and filters | Unique normalized name per Organization | Allow duplicates and avoid name-based category filters |
| Category deactivate with active children | Admin/pubic behavior | Allow; no cascade; suppress public results | Reject until services are separately inactive |
| Parent reactivation | Whether old offerings reappear publicly | Resume visibility when full chain is active | Require explicit offering reapproval |
| Facility Admin catalog reads | Workflow for selecting definitions | Read-only own-Organization definitions/categories | Organization Admin configures every offering |
| Availability enum/transitions | Department visibility | `FACILITY`/`DEPARTMENTS`; full-set replacement on PUT | Separate resource paths for each availability mode |
| Public service code | Stable detail locator and disclosure | Expose canonical code; no UUIDs in response | Use an opaque public identifier/slug |
| Description/category/price public fields | Privacy and commercial policy | Publish code/name/category; publish description/price only after approval; omit duration | Broader public catalog fields with reviewed privacy policy |
| Hard deletion and code reuse | Historical references | Soft-state only; never reuse code | Delete never-published, unreferenced definitions with strict audit |
| Optimistic locking | Lost update prevention | `@Version` plus ETag/If-Match | Expected-version request field; or no stale-client protection (not recommended) |
| Future booking/order snapshots | Historical reproducibility | Snapshot service identity and price/currency | Store FK only, which is not historically stable |

## 10. Test and release gates

Initial feature tests use synthetic Organization/Facility/Department/account fixtures in isolated H2 `create-drop` tests. Do not use PostgreSQL or real accounts for the initial implementation test suite.

- Entity and repository persistence: UUID generation, required fields, status defaults, normalized code, unique organization/code, no service-name uniqueness, FK restrictions and indexes.
- Cross-organization composite FK tests: category/service/Facility mismatch and Facility/Department mismatch.
- Service tests: parent/child checks, all scope levels, no implicit offering, atomic Department link replacement and audit transaction behavior.
- API tests: 401/403/404/409 responses; role/scope matrix; public visibility chain; no public internal IDs/status/audit fields.
- Pricing tests: BigDecimal storage, nonnegative amount, VND application default, same-currency override, absent-base behavior and precision once approved.
- Concurrency tests: optimistic version conflict and concurrent duplicate code. H2 tests are initial evidence only.
- H2 runtime/OpenAPI test must explicitly assert H2 URL/driver and `create-drop` before HTTP requests. PostgreSQL persistence verification remains a later release requirement.
- Before release, run PostgreSQL-specific tests for unique constraints, composite FKs, numeric scale and concurrency; do not infer them from H2.

## 11. Implementation sequence after approval

1. Resolve the pending choices that affect columns, uniqueness, public fields, availability transitions and concurrency.
2. Review composite-key/FK design against PostgreSQL and Hibernate mapping capabilities.
3. Create migrations only in the implementation phase; do not rely on production `ddl-auto` to alter schema.
4. Implement entities/repositories and H2 persistence tests.
5. Implement scoped service transactions, public predicates and audit events.
6. Implement DTOs/controllers and API/security/OpenAPI tests.
7. Run focused tests, full Gradle tests/build, then the approved PostgreSQL release checks.

No database, entity, migration, controller, service or route was changed in Phase 4.2.

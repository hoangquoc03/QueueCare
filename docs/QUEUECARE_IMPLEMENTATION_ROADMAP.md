# QUEUECARE Implementation Roadmap

**Basis:** source audit at `f54feac185037a6a2ee703acb85c71fbf3ef95f9` on 2026-12-17.
**State:** proposal only. No module implementation is authorized by this roadmap; wait for user review/approval before beginning a module.

## Current status addendum (2026-12-19)

This roadmap remains a historical proposal, not authorization to start the next feature phase. Since its source audit:

- The existing 45 REST operations have been covered by API documentation entries; OpenAPI Info, Bearer JWT security, and operation-level security metadata are configured. Runtime OpenAPI JSON/Swagger UI remain unverified.
- The eight existing public Discovery GET routes have been implemented with supported query filtering and database-side paging. The original Phase 3A discovery test plan is now a historical plan; H2 HTTP tests cover a subset of its proposed cases.
- Administrative User listing now uses database-side pagination and caller-derived SYSTEM/ORGANIZATION/FACILITY scope filtering rather than loading and paging the full account list in application memory.
- The latest full Gradle result is 149 total, 147 passed, 0 failed, 2 skipped; the opt-in PostgreSQL persistence test was skipped. PostgreSQL is not verified.
- The open decisions listed in the latest project audit remain unresolved. No booking, scheduling, queue, payment, notification, or clinical workflow is claimed as implemented.

## Guiding constraints

- Keep Java 17, Spring Boot, Gradle, PostgreSQL, Spring Security/JPA, JWT, BCrypt and the modular-monolith package structure.
- Do not add microservices, Docker, Redis, Kafka, a migration framework, or infrastructure components without a separate design decision.
- Do not modify PostgreSQL data or credentials as part of feature work.
- Keep patient identity/account separate from patient profile; keep Appointment separate from Encounter.
- Use DTOs, UUIDs, validation, transactional services, tenant/ownership checks, soft status where business records must be retained, and audit history for sensitive transitions.
- Add unit and HTTP tests for every module; use isolated H2 for routine tests and explicitly opt-in PostgreSQL integration tests for database-specific guarantees. Do not report skipped tests as PostgreSQL verification.
- Do not run Postman collections containing mutating requests against existing data without a clearly isolated test environment and explicit approval.

## Dependency-ordered phases

### Phase 0 — Stabilize existing behavior and verification

**Why first:** New scheduling and queue workflows depend on reliable identity, scopes, timestamps, audit records, and persistence.

Scope:

1. Fix and test failed-login audit persistence.
2. Define durable access-token/session revocation behavior; retain refresh-token rotation and revocation tests.
3. Make last active SYSTEM ADMIN protection safe under concurrent changes.
4. Fix patient PATCH response timestamps and test USER/ADMIN paths.
5. Improve malformed-body errors without exposing parser details.
6. Replace full-table admin account reads with scoped repository pagination.
7. Review tracked Postman environment values locally without exposing them; sanitize any real credentials.
8. Add tests for inactive parent Organization/Facility behavior and decide the desired discovery/creation policy.

Exit gates:

- Focused tests for each fix; full `./gradlew.bat test` and `./gradlew.bat build`.
- PostgreSQL integration test result reported separately from H2; no database-mutating test against the existing local database.
- Security tests cover anonymous, USER, SYSTEM/ORGANIZATION/FACILITY ADMIN, scope boundaries, IDOR, and concurrent last-admin changes.

### Phase 1 — Complete Foundation, Identity, master data, and Patient Profile

**Why:** These are the only currently implemented application domains and are prerequisites for tenant-safe discovery and booking.

Scope:

- Complete API-level tests and request/response documentation for all 45 existing routes.
- Confirm public versus authenticated data policy for Organization/Facility/Department reads.
- Confirm parent-status semantics for Facility and Department reads/writes.
- Verify filter/sort/pagination limits and error contracts.
- Verify bootstrap SYSTEM ADMIN behavior on startup without applying bootstrap credentials to an existing account.
- Document existing entities, FK gaps, status lifecycle, and security scope.

Exit gates:

- Each endpoint has a direct test or an explicit `IMPLEMENTED_NOT_VERIFIED` exception.
- API docs reflect actual controller contracts.
- No known patient ownership or admin-scope bypass remains.

### Phase 2 — Master-data extensions and Discovery follow-ups

**Prerequisites:** Phase 1; public-data policy and Facility/Department relationship rules agreed.

Scope:

- Facility working hours, closures/exceptions, and service availability.
- Discovery read APIs for organizations/facilities/departments with keyword search, active-state filtering, sorting, and pagination are now present for the existing routes. Additional location-based discovery remains a future scope item.
- Public responses expose only approved fields; administrative contact data remains private if policy requires.

Design decisions required before implementation:

- Location representation and search semantics (plain text/coordinates/region).
- Time zone and opening-hours format; holiday/exception precedence.
- Whether inactive parent Organization automatically suppresses child Facilities/Departments.

Exit gates: query/index review, anonymous-access tests, inactive parent/child tests, pagination/filter tests, response-privacy tests.

### Phase 3 — Medical Service Catalog

**Prerequisites:** Phase 2 master data.

Scope:

- Service category and service definitions.
- Facility/Department service association and availability.
- Price and effective-date model if prices vary by Facility or time.
- Admin CRUD with SYSTEM/ORGANIZATION/FACILITY scope; public discovery of enabled services only.

Exit gates: uniqueness/validity constraints, effective-date overlap tests, tenant isolation, public-field tests, audit tests.

### Phase 4 — Doctor Management

**Prerequisites:** Phase 1 identity/scope; Phase 2 Facility/Department; define clinical access model.

Scope:

- Doctor profile linked to an account; associations to Facility, Department, and specialty.
- Active/working status and profile visibility.
- Controlled creation and assignment by authorized administrators.

Decision gate:

- Do not add `ROLE_DOCTOR` automatically. Approve either current two-role model plus explicit permissions/capabilities, or a separately designed role extension with migration/backward-compatibility analysis.

Exit gates: no self-promotion, immutable account linkage policy, correct scope, ownership and privacy tests.

### Phase 5 — Doctor Schedule and Capacity

**Prerequisites:** Phase 3 service availability and Phase 4 doctor assignments.

Scope:

- Working schedules, slots, capacity, breaks, leave and exceptions.
- Available-slot read API and schedule management API.
- Prevent booking outside valid schedule, on inactive staff/facility/service, or beyond capacity.

Concurrency gate:

- Choose and test a database-backed reservation strategy (for example row lock or conditional atomic capacity update) before exposing booking.
- Add PostgreSQL concurrency tests; H2-only tests do not prove locking semantics.

### Phase 6 — Appointment and Booking

**Prerequisites:** patient ownership, active facility/department/service, doctor/schedule/slot availability.

Scope:

- Appointment and booking records, status transition history, cancellation/rescheduling, booking history.
- Patient may book only for a Patient Profile they own.
- Prevent over-capacity and duplicate requests; add idempotency where retries can create duplicate bookings.
- Admin changes constrained by scope; do not hard-delete appointments with downstream business activity.
- Define booking status/state machine before endpoint code.

Exit gates: negative authorization tests, state-transition table tests, duplicate/idempotency tests, PostgreSQL concurrent-slot tests, audit evidence.

### Phase 7 — Check-in and Encounter

**Prerequisites:** Appointment/Booking.

Scope:

- Check-in validates appointment, patient, Facility and date/status.
- Idempotently create or locate one Encounter for a check-in; prevent duplicate encounters on retries.
- Encounter records patient, appointment, Facility, Department, doctor, lifecycle timestamps and status.
- Preserve Appointment and Encounter as separate entities.

Exit gates: duplicate check-in tests, invalid/late/no-show policy, transaction and authorization tests.

### Phase 8 — Service Order and Service Task

**Prerequisites:** Encounter and Medical Service Catalog; clinical permission model approved.

Scope:

- One Encounter can contain multiple Service Orders; one order can contain multiple Service Tasks.
- Define who may create, authorize, assign, start, complete, cancel, or amend each item.
- Keep actor and transition history; no hard-delete after execution begins.

Exit gates: permission matrix, state transitions, transaction boundary and audit tests.

### Phase 9 — Queue Management and Waiting Areas

**Prerequisites:** Encounter, Check-in and configured Facility/Department service/waiting areas.

Scope:

- Queue, ticket, business date/number, waiting-area assignment, status transitions.
- Call-next, recall, skip, transfer, complete and cancel.
- Prevent duplicate ticket numbers and concurrent assignment to two staff.
- Maintain queue transfer/call history and audit high-impact actions.
- Human staff retain clinical triage authority; no AI emergency decisions.

Exit gates: PostgreSQL uniqueness and locking tests; double-call/double-assignment races; idempotency; role/scope tests.

### Phase 10 — Diagnostics

**Prerequisites:** Service Order/Task and Encounter.

Scope:

- Lab/imaging tasks, result records, verification, return-to-doctor state and attachment references.
- Only appropriately authorized clinical users can verify results.
- USER can access only results tied to an authorized patient/encounter.
- Minimize sensitive fields and avoid storing unnecessary diagnostic payloads.

Exit gates: result privacy, verification-role, immutable history, attachment access and lifecycle tests.

### Phase 11 — Patient Flow

**Prerequisites:** Check-in, Encounter, Queue, Service Tasks, Diagnostics.

Scope:

- Read-only aggregate of a patient journey:
  Booking → Check-in → Encounter → Queue → Consultation → Service → Diagnostics → Return to Doctor → Complete.
- Keep each module's records authoritative; aggregate is not a replacement source of truth.

Exit gates: consistency tests across module boundaries, scope/ownership tests, partial/failure-state handling.

### Phase 12 — Notifications

**Prerequisites:** appointment/check-in/queue/diagnostic events and notification consent policy.

Scope:

- Provider abstraction for booking confirmation/cancellation, reminders, queue calls/transfers, and results-ready messages.
- MVP may persist in-app notification events without real SMS/email provider.
- Avoid placing sensitive clinical detail in notification content.

Exit gates: delivery idempotency, retry behavior, privacy review, recipient ownership, provider failure tests.

### Phase 13 — Reporting

**Prerequisites:** stable Appointment, Queue, Encounter, Service and Diagnostic data.

Scope:

- Appointment/cancellation/no-show, wait time/throughput, Facility/Department workload and service utilization.
- All aggregates must apply tenant scope and avoid unnecessary personal identifiers.

Exit gates: query/index review, tenant-scoped report tests, time-zone/business-date definitions, privacy review.

### Phase 14 — End-to-end and release readiness

**Prerequisites:** prior approved phases.

Scope:

- API documentation, sanitized Postman workflow and isolated test environment.
- End-to-end synthetic journey from discovery through booking, check-in, queue, diagnostics and completion.
- PostgreSQL integration and concurrency suite separated from H2 suite.
- Deployment/configuration/security review, known limitations, backup/recovery and operational runbook.

Exit gates:

- Report exact test counts, skipped tests, database used, and whether Postman/E2E were actually run.
- No system-wide “complete” or security sign-off until all in-scope APIs and limitations have been reviewed.

## Approval checkpoint

Review the audit findings and phase order before starting implementation. The first recommended implementation batch is **Phase 0**, because it corrects reliability and security foundations that later booking and queue workflows depend on. After approval, implement one bounded module/fix batch at a time, validate it, report changed files and test evidence, then stop for review before the next module.

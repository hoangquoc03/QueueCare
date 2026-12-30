# QUEUECARE Discovery API Final Review Report

**Review date:** 2026-12-29  
**Review scope:** Documentation and read-only source verification only.  
**Conclusion:** **READY FOR PRODUCT OWNER APPROVAL** — this means ready to review and resolve the listed decisions. It does **not** mean approved for implementation.

## Review outcome

Re-read and cross-checked all five Discovery documents against current Backend security/account-principal, Facility Service, Doctor assignment, response/error, OpenAPI, and BFF source. Updated the Decision Register, Public API Contract, Implementation Plan, and this report. Updated the Source Audit only to record newly verified AccountRole/AccountStatus/JWT-filter behavior relevant to the requested role and account-state questions.

## Technical facts established

- Existing Facility routes remain as-built: `GET /api/v1/facilities`, `GET /api/v1/facilities/{id}`, and `GET /api/v1/organizations/{organizationId}/facilities`. Their response contract was not changed. The current Facility DTO returns nullable email and phone; this exposure is not privacy approval.
- `GET /api/v1/facilities/{facilityId}/services` and `GET /api/v1/facilities/{facilityId}/doctors` are **PROPOSED / NOT FOUND** in current Backend source. The Admin Facility Service and Admin/Doctor Self DTOs are not Patient contracts.
- The current `PageResponse` always includes `totalElements` and `totalPages`. Therefore a new list cannot use it without exposing counts; count-free pagination requires a separately approved response shape.
- `DoctorFacility` dates are `LocalDate`. Source rejects end-before-start at assignment creation but does not define inclusive/exclusive boundaries, current-date timezone, or open-ended assignment validity.
- Backend `ApiErrorResponse` includes `success`, `message`, `data`, `errors`, `timestamp`, and `path`. Existing BFF error normalization keeps HTTP status/message/field errors but drops `timestamp` and `path`; the desired BFF envelope remains pending.
- `SecurityConfig` permits anonymous GETs under `/api/v1/facilities/**`; any nested proposed route would match that broad rule unless explicitly protected. The access matrix and matching OpenAPI policy must be decided before implementation.
- `Account` stores a set of roles; `AccountPrincipal` maps every assigned role to an authority and source defines no role priority. The JWT filter reloads the account and installs a principal only when status is `ACTIVE`; `INACTIVE`, `LOCKED`, or `PENDING_VERIFICATION` accounts do not authenticate through that filter. On public `permitAll` paths, source configuration does not require an active account. These are source facts only; request behavior was not runtime-tested and they do not choose the Discovery policy.
- When bootstrap is configured, `BootstrapSystemAdmin` assigns both `ROLE_USER` and `ROLE_ADMIN` to its account. This verifies the combination is supported by source logic, not that an account exists in a runtime database.
- Current Admin/Doctor BFF helpers check `ACTIVE` plus their corresponding role (and AdminScope for Admin). No Patient Discovery BFF route/helper exists; these checks do not determine the policy for new routes.

## Discrepancies and unresolved technical items

- Existing `GET /api/v1/services` is authenticated in `SecurityConfig`, while `OpenApiConfiguration` classifies its list handler as public. This source discrepancy is recorded; this review did not alter either side.
- Existing BFF error behavior differs from the full Backend envelope. The documents now distinguish the two and record preserve-vs-normalize as pending.
- `NEXT_PUBLIC_API_BASE_URL` is used in the shared BFF client. Its browser-bundle exposure has not been verified; the documents no longer claim the Backend URL is conclusively server-only.
- Multi-role access, public-route behavior for logged-in/inactive accounts, and role-combination precedence remain business/security policy decisions. Backend and BFF must apply the same approved rule.
- No documentation inconsistency was intentionally reconciled by changing source behavior. The proposed endpoint contracts remain conditional on approval.

## Product Owner / owner decisions still pending

1. Approve/reject the proposed endpoints and select access for anonymous, `ROLE_USER`, `ROLE_DOCTOR`, and `ROLE_ADMIN`.
2. Approve exact Facility Service and Doctor public fields, including Facility contact-field policy; retain explicit exclusions for Doctor email, phone, date of birth, gender, account data, doctor code, license number, AdminScope, credentials, notes, and audit timestamps.
3. Decide active-state visibility for service offerings and the Doctor/assignment/Facility/Organization/Department chain.
4. Define assignment start/end inclusion, timezone/current date, and null end-date behavior.
5. Approve keyword fields, limits, normalization/case/diacritic behavior, wildcard handling, unknown/repeated parameters, and filter-miss status.
6. Approve exact sort keys/directions/tie-breaks; pagination index/defaults/maximum; and whether total counts may be disclosed.
7. Decide Department/Service/DoctorSpecialty filters, public Service identifier, price/effective-price/currency, Doctor detail endpoint, and BFF error envelope.
8. Decide the role-combination matrix (including USER+DOCTOR and ADMIN+another role), whether login changes access to public endpoints, and behavior for anonymous and INACTIVE/LOCKED/PENDING_VERIFICATION accounts.

**Business decisions still PENDING:** D-06–D-19, D-22–D-29, and D-32–D-33. D-21 remains DEFERRED; D-05 and D-20 are source facts marked NOT APPLICABLE. D-01–D-04 remain APPROVED as previously recorded.

## Technical Owner Actions still pending

| ID | Action | Status | Closure evidence required |
|---|---|---|---|
| D-30 | Review and resolve or formally track the `/api/v1/services` OpenAPI/SecurityConfig discrepancy. | PENDING TECHNICAL VERIFICATION | Recorded review and source/config evidence of correction or explicit tracked disposition. |
| D-31 | Verify whether `NEXT_PUBLIC_API_BASE_URL` is embedded in a browser bundle. | PENDING TECHNICAL VERIFICATION | Actual bundle-boundary inspection evidence. No build/bundle inspection was run for this documentation task. |

The full decision text, impact, status, evidence, and responsible approver are in the [Decision Register](QUEUECARE_DISCOVERY_DECISION_REGISTER.md).

## Documents reviewed and updated

- [Discovery API Source Audit](QUEUECARE_DISCOVERY_API_SOURCE_AUDIT.md)
- [Discovery Public API Contract](QUEUECARE_DISCOVERY_PUBLIC_API_CONTRACT.md)
- [Discovery Decision Register](QUEUECARE_DISCOVERY_DECISION_REGISTER.md)
- [Discovery Implementation Plan](QUEUECARE_DISCOVERY_IMPLEMENTATION_PLAN.md)
- [Discovery API Final Review Report](QUEUECARE_DISCOVERY_API_FINAL_REVIEW_REPORT.md)

## Scope confirmation

No Backend or Frontend/BFF source was changed. No database or migration was accessed or changed. No runtime API was called. No build, test, or migration command was run. No mock data was created. No commit or push was made. D-30 and D-31 remain unverified and are not represented as complete.

**Stop point:** Await Product Owner/authorized-owner review. Do not start implementation from this report or from any proposed contract field until separate approval is recorded.

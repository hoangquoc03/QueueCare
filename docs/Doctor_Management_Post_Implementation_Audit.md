# Doctor Management Post-Implementation Audit

## Conclusion

**CONDITIONAL PASS**

The implementation maps real Doctor APIs through the Next.js BFF and the core Profile, Assignment, Account, Service, Schedule, and Exception flows are connected. The implementation does not use mock data or unsupported mutation endpoints.

The verdict is not unconditional PASS because several frontend hardening gaps remain:

- Doctor Service options include services from all assignment records instead of only ACTIVE assignments.
- Already-added Doctor Services are not removed from the add-service dropdown.
- Several Admin BFF routes rely on Backend validation instead of validating UUID parameters and role in the BFF itself.
- Detail refresh does not explicitly enter the loading state on retry.

No Backend or database code was changed. No runtime API call or Postman call was made.

## Verification matrix

| Area | Evidence | Result |
|---|---|---|
| Doctor Profile CRUD | `doctors-api.ts`; `/api/admin/doctors` and `/[id]` BFF | PASS |
| Facility/Department Assignment | `DoctorDetailPage`; list/create/status BFF routes | PASS |
| Account Linking | POST `[id]` forwards `/account`; exact `{accountId}` payload | PASS |
| Specialty | Specialty IDs and primary ID sent by create/update DTO | PASS |
| Doctor Service | GET/POST/PATCH status routes and UI | CONDITIONAL |
| Schedule | existing list/create/update/status BFF and UI | PASS |
| Schedule Exception | GET/POST/PUT/DELETE BFF and UI | PASS |

## Findings

| Severity | ID | Finding | Evidence |
|---|---|---|---|
| MEDIUM | UI-001 | Doctor Service options are not limited to ACTIVE Doctor assignments. | `doctor-detail-page.tsx:122-125` uses every assignment's Facility ID, not `assignment.status === ACTIVE`. |
| MEDIUM | UI-002 | Existing Doctor Services are not excluded from the add-service dropdown. | `doctor-detail-page.tsx:383,401` shows all Facility Services; `doctorServices` is separate and no filter excludes existing IDs. |
| MEDIUM | SEC-001 | Admin BFF routes do not themselves validate ROLE_ADMIN or UUID consistently. Backend remains authoritative. | Doctor routes at `frontend/src/app/api/admin/doctors`; only `[id]/route.ts` validates UUID for GET/PUT/POST. |
| LOW | UI-003 | Detail retry does not set `loading=true`; refresh is functional but loading feedback is weaker. | `doctor-detail-page.tsx:101-139` has loading state but no synchronous retry loading assignment. |
| LOW | UI-004 | Account list can show accounts outside the current AdminScope. Backend rejects them. | `doctor-detail-page.tsx:313-320` filters only status/roles/current account, while scope is enforced by Backend. |
| INFO | INT-001 | Assignment update UI is intentionally absent. | Assignment table at `doctor-detail-page.tsx:358` provides status only. |
| INFO | INT-002 | Account unlink/change UI is intentionally absent. | `doctor-detail-page.tsx:365-372` shows linked state and explanatory text. |

## Static validation evidence

The implementation has passed the project static checks previously run:

- TypeScript: passed.
- ESLint: passed with 0 errors and 4 warnings in `.github/modernize/.runtime`.
- Unit tests: 8/8 passed.
- Production build: passed.

No React runtime or HTTP runtime verification was performed, as prohibited for this audit.

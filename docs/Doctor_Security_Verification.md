# Doctor Security Verification

## Conclusion

**CONDITIONAL PASS**

The Browser never calls the Backend directly, tokens are not exposed in client code, and Backend scope/role enforcement remains authoritative. The Admin BFF routes do not consistently duplicate explicit ROLE_ADMIN or UUID checks; the Backend performs these checks and the UI has an Admin RouteGuard.

## Security matrix

| Check | Result | Evidence |
|---|---|---|
| Browser-to-Backend direct call | PASS | Doctor API clients call same-origin `/api/admin/...`; server BFF calls `backendRequest` |
| Access token exposure | PASS | `ACCESS_TOKEN_COOKIE` is read server-side by Next route handlers |
| Browser JWT storage | PASS | No `localStorage` or `sessionStorage` usage found in Doctor implementation |
| Backend ROLE_ADMIN | PASS | Backend Doctor controllers have `ROLE_ADMIN` PreAuthorize |
| AdminScope Backend enforcement | PASS | Doctor, Assignment, Service, and Schedule services apply scope checks |
| Admin RouteGuard | PASS | AdminShell wraps normal Admin routes in `RouteGuard requiredRole="ROLE_ADMIN"` |
| IDOR/foreign IDs | PASS at Backend | Doctor and relationship lookups are scoped in services |
| Explicit BFF role gate | CONDITIONAL | BFF routes forward the access token but mostly do not check account role themselves |

## BFF implementation

The Doctor BFF route handlers read the httpOnly access-token cookie and call `backendRequest` with Authorization header. The token is not returned to Browser code.

Evidence:

- `frontend/src/app/api/admin/doctors/route.ts`
- `frontend/src/app/api/admin/doctors/[id]/route.ts`
- `frontend/src/app/api/admin/doctors/[id]/facilities/route.ts`
- `frontend/src/app/api/admin/doctors/[id]/services/route.ts`
- `frontend/src/app/api/admin/doctors/[id]/schedule-exceptions/route.ts`
- `frontend/src/lib/api/backend-client.ts`

## Finding SEC-001

**MEDIUM - Defense-in-depth gap**

Some BFF route handlers do not explicitly validate:

- account role `ROLE_ADMIN`;
- UUID path parameters for every route.

They rely on:

1. the `ACCESS_TOKEN_COOKIE`;
2. Backend `PreAuthorize("hasAuthority('ROLE_ADMIN')")`;
3. Backend `AuthorizationService` scope checks.

This prevents unauthorized or cross-scope operations because Backend remains authoritative. It does not prevent malformed IDs from reaching Backend for routes without local UUID checks.

## Account linking

The UI filters inactive accounts, Admin accounts, already-Doctor-role accounts, and the current account. The Backend additionally rejects:

- inactive accounts;
- Admin accounts;
- already linked accounts;
- accounts outside organization/facility scope.

No Frontend role assignment is performed.

## IDOR

The Doctor detail route uses the selected doctor ID, while Assignment, Service, and Schedule endpoints combine it with the relationship ID and are checked in services:

- Doctor scope: assignment facility/organization.
- Assignment: belongs to requested Doctor and Facility scope.
- Doctor Service: belongs to requested Doctor and Facility scope.
- Schedule/Exception: belongs to requested Doctor and assignment scope.

No runtime verification was performed.

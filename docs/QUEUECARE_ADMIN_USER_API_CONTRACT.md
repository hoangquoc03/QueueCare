# Administrative User List API Contract

**Status (2026-12-19):** Implemented with database-side pagination and principal-derived scope filtering. The HTTP integration tests use synthetic H2 fixtures; they do not verify PostgreSQL. No backend/runtime deployment or database connection was used for this status update.

## Endpoint

`GET /api/v1/admin/users`

The endpoint requires an authenticated active account with `ROLE_ADMIN`. The caller's persisted principal scope is authoritative; query parameters cannot grant or change organization/facility access.

## Pagination

| Parameter | Default | Contract |
|---|---:|---|
| `page` | `0` | Non-negative integer. Exactly one value is allowed. |
| `size` | `20` | Integer from 1 through 100. Exactly one value is allowed. |

Malformed values, integer overflow, duplicate `page`/`size`, and offsets beyond the supported JPA integer offset range return HTTP 400. Values are not clamped.

## Sorting

When omitted, sorting is `createdAt,asc`. Sort values use Spring's `sort=property,direction` format; direction may be omitted (ascending). Multiple sort values are supported for compatibility with Spring pageable clients, for example:

```text
?sort=status,asc&sort=email,desc
```

Allowed properties are `id`, `email`, `fullName`, `phone`, `status`, `adminScope`, `organizationId`, `facilityId`, `createdAt`, and `updatedAt`. `passwordHash`, `sessionVersion`, and collection-valued `roles` are not sortable. Unsupported properties/directions and repeated sort properties return HTTP 400. An ascending `id` order is appended when the client has not explicitly sorted by `id`, providing deterministic page boundaries.

No search/filter parameter is currently part of this endpoint's contract. Unknown query parameters are ignored and never affect authorization.

## Scope behavior

- SYSTEM ADMIN: all accounts.
- ORGANIZATION ADMIN: accounts whose `organizationId` matches the authenticated principal's organization, excluding SYSTEM ADMIN accounts.
- FACILITY ADMIN: accounts whose `facilityId` matches the authenticated principal's facility, excluding SYSTEM ADMIN accounts.
- USER and anonymous callers: denied by the existing security configuration.

The response envelope and `AccountResponse` fields are unchanged. Page metadata remains `content`, `page`, `size`, `totalElements`, and `totalPages`.

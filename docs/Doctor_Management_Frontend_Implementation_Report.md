# Doctor Management Frontend Implementation Report

## Summary

The Frontend now exposes the Doctor APIs implemented by the Backend through Next.js BFF routes. Unsupported assignment update, account unlink/change, and Doctor Service update/remove operations are not simulated.

## API Mapping

| Area | Frontend API client | BFF route | Backend endpoint |
|---|---|---|---|
| Doctor list/detail | `doctors-api.ts` | `/api/admin/doctors`, `/api/admin/doctors/[id]` | `/api/v1/admin/doctors` |
| Doctor create/update/status | `doctors-api.ts` | `/api/admin/doctors`, `/[id]`, `/[id]/status` | matching `/api/v1/admin/doctors` routes |
| Assignment list/create/status | `doctors-api.ts` | `/api/admin/doctors/[id]/facilities`, `/.../status` | `/api/v1/admin/doctors/{doctorId}/facilities` |
| Account linking | `doctors-api.ts` | POST `/api/admin/doctors/[id]` | POST `/api/v1/admin/doctors/{id}/account` |
| Doctor services | `services-api.ts` | `/api/admin/doctors/[id]/services` | matching `/api/v1/admin/doctors/{doctorId}/services` routes |
| Schedule exceptions | `schedules-api.ts` | `/api/admin/doctors/[id]/schedule-exceptions` | matching `/api/v1/admin/doctors/{doctorId}/schedule-exceptions` routes |

## UI Delivered

- Doctor list search, Facility filter, Specialty filter, Status filter, sorting, pagination.
- Doctor detail route with Profile, Facilities & Departments, Account, Specialties, Services, Schedules, and Schedule Exceptions tabs.
- Assignment create/status UI with Facility-to-Department dependency and confirmation.
- Account linking UI using the existing Admin User list; unlink/change is not shown.
- Doctor Service add/status UI with active Facility Services from assigned Facilities.
- Schedule Exceptions create/edit/delete UI on both Schedule and Doctor Detail pages.

## Unsupported or unavailable

- Assignment content update: no Backend API.
- Assignment date/Facility/Department edit: not shown.
- Account unlink or account change: no Backend API or policy.
- Doctor Service update/remove: no Backend API.
- Automatic INACTIVE lifecycle for Doctor, expired assignments, or related entities: not implemented.

## Validation

Run after implementation:

- TypeScript: passed
- ESLint: passed with 4 existing warnings in `.github/modernize/.runtime`
- Unit tests: passed, 8 tests
- Production build: passed

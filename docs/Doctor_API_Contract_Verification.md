# Doctor API Contract Verification

## Doctor Profile

| Operation | Frontend | BFF | Backend | Verification |
|---|---|---|---|---|
| List | `getDoctors` | `GET /api/admin/doctors` | `GET /api/v1/admin/doctors` | PASS |
| Create | `createDoctor` | `POST /api/admin/doctors` | `POST /api/v1/admin/doctors` | PASS |
| Detail | `getDoctor` | `GET /api/admin/doctors/[id]` | `GET /api/v1/admin/doctors/{id}` | PASS |
| Update | `updateDoctor` | `PUT /api/admin/doctors/[id]` | `PUT /api/v1/admin/doctors/{id}` | PASS |
| Status | `updateDoctorStatus` | `PATCH /api/admin/doctors/[id]/status` | `PATCH /api/v1/admin/doctors/{id}/status` | PASS |

The Doctor list forwards `page`, `size`, `sort`, `keyword`, `status`, `facilityId`, and `specialtyId`, matching Backend query support. No Department filter is added.

Evidence:

- `frontend/src/lib/api/doctors-api.ts:90-113`
- `frontend/src/app/api/admin/doctors/route.ts`
- `frontend/src/app/api/admin/doctors/[id]/route.ts`

## Facility/Department Assignment

| Operation | BFF | Backend | Result |
|---|---|---|---|
| List | `GET /api/admin/doctors/[id]/facilities` | `GET /api/v1/admin/doctors/{doctorId}/facilities` | PASS |
| Create | `POST /api/admin/doctors/[id]/facilities` | `POST /api/v1/admin/doctors/{doctorId}/facilities` | PASS |
| Status | `PATCH .../[assignmentId]/status` | `PATCH /api/v1/admin/doctors/{doctorId}/facilities/{assignmentId}/status` | PASS |

The create payload contains `facilityId`, `departmentId`, `startDate`, and `endDate`, matching `DoctorFacilityRequest` and `DoctorFacilityInput`.

Verification:

- Facility change explicitly clears Department ID and Department options in `doctor-detail-page.tsx:397`.
- Department options are fetched by selected Facility in `doctor-detail-page.tsx:142-160`.
- The submit button requires Facility, Department, and startDate.
- endDate is optional and serialized as `null`.
- No Assignment update endpoint or UI is present.
- Status uses the actual `assignment.id`.

## Account Linking

The account route is `POST /api/admin/doctors/[id]` in the `[id]` route implementation. It does not conflict with Doctor creation:

- Creation uses `POST /api/admin/doctors`.
- Account linking uses `POST /api/admin/doctors/[id]`.
- Doctor update uses `PUT /api/admin/doctors/[id]`.

The implementation forwards:

```json
{"accountId":"<UUID>"}
```

This matches `LinkDoctorAccountRequest(accountId)`. Evidence:

- Frontend: `doctors-api.ts:144-149`
- BFF: `app/api/admin/doctors/[id]/route.ts:31-44`
- Backend: `DoctorAdminController.java:91-98`

The UI does not grant `ROLE_DOCTOR`; it only posts the Account ID and Backend adds the role.

## Doctor Specialty

Create/update sends `specialtyIds` and `primarySpecialtyId` to the Doctor profile endpoints. This matches `DoctorCreateRequest` and `DoctorUpdateRequest`. No separate unsupported Specialty mutation endpoint is called.

## Doctor Service

| Operation | BFF | Backend | Result |
|---|---|---|---|
| List | `GET /api/admin/doctors/[id]/services` | `GET /api/v1/admin/doctors/{doctorId}/services` | PASS |
| Add | `POST /api/admin/doctors/[id]/services` | `POST /api/v1/admin/doctors/{doctorId}/services` | PASS |
| Status | `PATCH /.../services/[serviceId]/status` | `PATCH /.../services/{id}/status` | PASS |

The add payload is `{ "facilityServiceId": "<UUID>" }`, matching `DoctorServiceRequest`.

Finding:

- **MEDIUM:** options are based on Facility assignments rather than active assignments and existing Doctor Services are not filtered.
- No Doctor Service update or delete is present.

## Schedule

`/api/admin/doctors/[id]/schedules` and `/[scheduleId]` routes forward matching Backend GET/POST/PUT/PATCH endpoints. Payload fields match `DoctorScheduleRequest`.

## Schedule Exceptions

| Operation | BFF | Backend | Result |
|---|---|---|---|
| List | GET `/api/admin/doctors/[id]/schedule-exceptions` | matching Backend GET | PASS |
| Create | POST `/schedule-exceptions` | matching Backend POST | PASS |
| Update | PUT `/schedule-exceptions/[exceptionId]` | matching Backend PUT | PASS |
| Delete | DELETE `/schedule-exceptions/[exceptionId]` | matching Backend DELETE | PASS |

Payload fields match `ScheduleExceptionRequest`: `doctorScheduleId`, `doctorFacilityId`, `exceptionDate`, `startTime`, `endTime`, `exceptionType`, `reason`.

Exception types are the exact Backend enum values:

- `DAY_OFF`
- `TIME_CHANGE`
- `EXTRA_WORK`

Delete is confirmed by `ConfirmDialog`. Mutation success increments the refresh key and reloads data. No mock exception data is present.

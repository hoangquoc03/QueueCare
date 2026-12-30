# Doctor API Inventory

Status values follow the audit contract:

- IMPLEMENTED
- PARTIALLY IMPLEMENTED
- NOT FOUND

## Doctor Profile APIs

| Method | Endpoint | Request DTO / parameters | Response | Authorization and validation | Status |
|---|---|---|---|---|---|
| GET | `/api/v1/admin/doctors` | `facilityId`, `specialtyId`, `status`, `keyword`, `page`, `size`, `sort=fullName,asc|desc` | `PageResponse<DoctorResponse>` | `ROLE_ADMIN`; scoped AdminScope; stable sort adds ID | IMPLEMENTED |
| POST | `/api/v1/admin/doctors` | `DoctorCreateRequest` | `DoctorResponse`, HTTP 201 | `ROLE_ADMIN`; validation; duplicate code; scoped assignments; active specialties | IMPLEMENTED |
| GET | `/api/v1/admin/doctors/{id}` | UUID path | `DoctorResponse` | `ROLE_ADMIN`; scoped Doctor and assignments | IMPLEMENTED |
| PUT | `/api/v1/admin/doctors/{id}` | `DoctorUpdateRequest` | `DoctorResponse` | `ROLE_ADMIN`; scoped Doctor; specialty replacement | IMPLEMENTED |
| PATCH | `/api/v1/admin/doctors/{id}/status` | `StatusUpdateRequest` | `DoctorResponse` | `ROLE_ADMIN`; scoped Doctor | IMPLEMENTED |

Evidence: `DoctorAdminController.java:38-128`; `DoctorManagementService.java`.

## Doctor Facility/Department Assignment APIs

| Method | Endpoint | Request DTO / parameters | Response | Authorization and validation | Status |
|---|---|---|---|---|---|
| GET | `/api/v1/admin/doctors/{doctorId}/facilities` | doctorId | `List<DoctorFacilityResponse>` | `ROLE_ADMIN`; scoped Doctor and filtered Facilities | IMPLEMENTED |
| POST | `/api/v1/admin/doctors/{doctorId}/facilities` | `DoctorFacilityRequest` | `DoctorFacilityResponse`, HTTP 201 | active Doctor/Facility/Department; same-Facility Department; duplicate check; scope | IMPLEMENTED |
| PATCH | `/api/v1/admin/doctors/{doctorId}/facilities/{assignmentId}/status` | `StatusUpdateRequest` | `DoctorFacilityResponse` | scope and parent-status validation | IMPLEMENTED |
| PUT/PATCH | assignment content endpoint | NOT FOUND | NOT FOUND | No implemented route or DTO update service | NOT FOUND |

Evidence: `DoctorAdminController.java:100-129`; `DoctorManagementService.java:263-317`.

## Account linking

| Method | Endpoint | Request DTO | Response | Validation | Status |
|---|---|---|---|---|---|
| POST | `/api/v1/admin/doctors/{id}/account` | `LinkDoctorAccountRequest(accountId)` | `DoctorResponse` | active account, not admin, no duplicate account, scope, adds `ROLE_DOCTOR` | IMPLEMENTED |
| DELETE/change link | No endpoint | NOT FOUND | NOT FOUND | No unlink/change API | NOT FOUND |

Evidence: `DoctorAdminController.java:91-98`; `DoctorManagementService.java:213-260`.

## Specialty APIs

The generic Specialty CRUD exists. Doctor specialties are not managed by dedicated `/doctor/{id}/specialties` routes; they are replaced by `specialtyIds` and `primarySpecialtyId` during Doctor create/update.

| Method | Endpoint | Request | Status |
|---|---|---|---|
| POST/PUT | `/api/v1/admin/doctors` and `/{id}` | `specialtyIds`, `primarySpecialtyId` | IMPLEMENTED for profile lifecycle |
| GET | Doctor detail/list response includes specialties | `DoctorSpecialtyResponse` | IMPLEMENTED |
| Dedicated add/remove/update | NOT FOUND | NOT FOUND |

## Doctor Service APIs

| Method | Endpoint | Request/Response | Validation | Status |
|---|---|---|---|---|
| GET | `/api/v1/admin/doctors/{doctorId}/services` | `List<DoctorServiceResponse>` | scoped Doctor/Facility | IMPLEMENTED |
| POST | `/api/v1/admin/doctors/{doctorId}/services` | `DoctorServiceRequest(facilityServiceId)` | active parent statuses; active Facility assignment; duplicate; scope | IMPLEMENTED |
| PATCH | `/{id}/status` | `StatusUpdateRequest` | active parent/status/assignment checks | IMPLEMENTED |
| PUT | relation update | NOT FOUND | No relation-update API | NOT FOUND |
| DELETE | relation removal | NOT FOUND | No unlink/remove API | NOT FOUND |

Evidence: `DoctorServiceController.java`; `DoctorServiceManagementService.java`.

## Doctor Self APIs

| Method | Endpoint | Request | Behavior | Status |
|---|---|---|---|---|
| GET | `/api/v1/doctors/me` | None | authenticated account resolved to linked Doctor | IMPLEMENTED |
| PATCH | `/api/v1/doctors/me` | `DoctorSelfUpdateRequest` | updates subset of profile | IMPLEMENTED |
| GET | `/api/v1/doctors/me/facilities` | None | active assignments for current Doctor | IMPLEMENTED |
| GET | `/api/v1/doctors/me/services` | None | active valid Doctor services | IMPLEMENTED |
| GET | `/api/v1/doctors/me/schedules` | None | active schedules for current Doctor | IMPLEMENTED |
| GET | `/api/v1/doctors/me/schedule-exceptions` | None | active assignment exceptions for current Doctor | IMPLEMENTED |

All self endpoints rely on authenticated Account plus linked Doctor lookup. No client-supplied Doctor ID is accepted.

Evidence: `DoctorSelfController.java`; `DoctorSelfService.java`; `DoctorScheduleManagementService.java`.

## Schedule APIs

Admin schedule and exception CRUD APIs exist. Their detail validation is in `DoctorScheduleManagementService`, including Facility/Department match, active status, date/time range, overlap, and exception rules.

Key missing frontend BFF routes:

- doctor account link
- doctor facility assignment create/status
- doctor services
- schedule exceptions

Frontend currently exposes only Doctor profile CRUD/status and schedule list/create/update/status in BFF implementations.

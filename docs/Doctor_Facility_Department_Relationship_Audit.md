# Doctor-Facility-Department Relationship Audit

## Verdict

The Doctor-Facility-Department relation is **PARTIALLY COMPLETE**.

It is implemented as a combined `DoctorFacility` assignment that contains all three entities: Doctor, Facility, and Department. There is no separate DoctorDepartment entity.

## Relationship model

`DoctorFacility` is mapped to `doctor_facilities` and has:

- mandatory Doctor
- mandatory Facility
- mandatory Department
- ACTIVE/INACTIVE status
- mandatory start date
- optional end date

Evidence: `DoctorFacility.java:19-56`.

The database schema requires all foreign keys and validates `end_date >= start_date`. It also has an active partial unique index on `(doctor_id, facility_id, department_id)`.

Evidence: `V20261229_01__doctor_management.sql:76-86,140-143`.

## Facility assignment

| Capability | Status | Evidence |
|---|---|---|
| Assign Doctor to Facility | IMPLEMENTED | `POST /api/v1/admin/doctors/{doctorId}/facilities` |
| List assignments | IMPLEMENTED | `GET /{doctorId}/facilities` |
| Update assignment | NOT FOUND | No PUT/PATCH assignment update endpoint or update service method |
| Change status | IMPLEMENTED | `PATCH /{doctorId}/facilities/{assignmentId}/status` |
| Duplicate active assignment | IMPLEMENTED | Service check plus DB partial unique index |
| Doctor validation | IMPLEMENTED | Doctor existence and active status checked |
| Facility validation | IMPLEMENTED | Facility existence/status and scope checked |
| Department validation | IMPLEMENTED | Department existence/status/facility match checked |
| Date validation | IMPLEMENTED | Service and DB reject end before start |
| Expired assignment handling | NOT DEFINED | Status is not automatically changed based on `endDate` |

## Department mechanism

Department is embedded in `DoctorFacility`, not modeled independently. A schedule may additionally carry `departmentId`, but it must belong to the assignment's Facility.

Assignment creation:

1. verifies Doctor is active;
2. validates end date;
3. loads Facility and Department;
4. verifies scope;
5. verifies Facility and Department are active;
6. verifies Department belongs to Facility;
7. prevents an active duplicate.

Evidence: `DoctorManagementService.java:277-317`.

`DoctorScheduleManagementService.getDepartmentForAssignment` repeats the same Facility and active checks before saving a schedule.

Evidence: `DoctorScheduleManagementService.java:342-349`.

## Answered relationship questions

- **Multiple Facilities per Doctor:** Yes, multiple active assignments are possible.
- **Multiple Doctors per Facility:** Yes.
- **Multiple Departments per Facility for one Doctor:** Yes, because assignment uniqueness includes Department.
- **Doctor across Departments in multiple Facilities:** Yes, provided assignments exist.
- **Doctor in Department from another Facility:** No, assignment and schedule validation reject mismatches.
- **Department outside assignment Facility:** No, rejected.
- **Department inactive:** Assignment creation and reactivation checks reject it.
- **Facility inactive:** Assignment creation/reactivation reject it.
- **Doctor inactive:** Assignment creation/reactivation reject it.
- **End date expiry:** No automatic lifecycle transition is defined.

## Assignment API gap

Only create, list, and status change are implemented. There is no API to change Facility or Department or dates. `DoctorFacility` entity has an `update(...)` method, but no controller or service method invokes it.

Evidence: `DoctorFacility.java:45-50`; `DoctorAdminController.java:100-129`.

## Frontend gap

The frontend:

- can list assignments through `getDoctorFacilities`;
- shows assignment dependencies on the Schedule page;
- does not provide add assignment;
- does not provide edit assignment;
- does not provide assignment status change.

Evidence: `frontend/src/lib/api/doctors-api.ts:106-112`, `frontend/src/components/schedules/schedules-page.tsx`.

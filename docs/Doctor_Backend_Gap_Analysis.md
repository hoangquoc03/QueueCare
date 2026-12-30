# Doctor Backend Gap Analysis

## Summary

| Area | Current state |
|---|---|
| Doctor Profile | Core lifecycle implemented, but account unlink and duplicate license validation are missing. |
| Doctor-Facility | Create/list/status are implemented; assignment content update is missing. |
| Doctor-Department | Implemented through the Facility assignment and schedule Department fields; no independent lifecycle/API. |
| Doctor-Account | Initial link and ROLE_DOCTOR grant are implemented; unlink/change is missing. |
| Doctor-Specialty | Implemented inside create/update profile, with primary-specialty support. |
| Doctor-Service | Add/list/status implemented; update/remove missing. |
| Doctor Self | Account-derived profile, facilities, services, schedules, and exceptions are implemented. |

## Gap table

| ID | Hạng mục | Hiện trạng | Thiếu | Mức độ | File bằng chứng |
|---|---|---|---|---|---|
| GAP-001 | Assignment update | Assignment entity has `update`, but no API/service route uses it | PUT/PATCH assignment content endpoint, DTO, scope and date validation | HIGH | `DoctorFacility.java:45-50`; `DoctorAdminController.java:100-129` |
| GAP-002 | Account unlink/change | Initial link exists only | Change/unlink endpoint and transaction/role policy | HIGH | `DoctorManagementService.java:213-260`; `DoctorAdminController.java:91-98` |
| GAP-003 | License duplicate | No duplicate constraint or service check | Repository/DB rule decision; currently no validation | HIGH/MEDIUM | `Doctor.java:44-45`; `V20261229_01__doctor_management.sql:23` |
| GAP-004 | Department list filter | Doctor list lacks Department filter | `departmentId` query and repository subquery/specification | MEDIUM | `DoctorAdminController.java:49-59`; `DoctorRepository.java:36-94` |
| GAP-005 | Doctor-Service update/remove | Add/list/status implemented only | update or delete endpoint and lifecycle policy | MEDIUM | `DoctorServiceController.java:24-53` |
| GAP-006 | Doctor-Service frontend | Backend exists but UI/API surface incomplete | BFF and UI for add/list/status | MEDIUM | `frontend/src/components/services`; no Doctor service API module/routes |
| GAP-007 | Assignment frontend | Backend exists but UI incomplete | BFF routes and UI for add/edit/status | HIGH | `frontend/src/lib/api/doctors-api.ts:106-112` |
| GAP-008 | Account-link frontend | Backend exists but UI incomplete | BFF route and UI for account selection/link | HIGH | no `/account` frontend route |
| GAP-009 | Doctor deactivate cascade | Status change only changes Doctor status | Define and implement effects on assignments/schedules/services | HIGH | `DoctorManagementService.java:188-201` |
| GAP-010 | Assignment expiry | Date stored but not lifecycle-automated | Define whether expired means INACTIVE or derived-only | MEDIUM | `DoctorFacility.java:33-56`; SQL date constraint |
| GAP-011 | Account role unlink | Initial link adds ROLE_DOCTOR | Define whether unlink or account/status change removes role | HIGH | `DoctorManagementService.java:213-260`; `Account.java:addRole` |
| GAP-012 | License uniqueness policy | Not defined | Product decision: blank, local, national, or regional uniqueness | MEDIUM | `DoctorCreateRequest.java:23`; `Doctor.java:44-45` |
| GAP-013 | Assignment overlap | Active duplicate is prevented by exact Doctor/Facility/Department | Multi-department assignments can coexist; date-overlap policy is NOT DEFINED | MEDIUM | `DoctorFacilityRepository.java`; SQL partial unique index |
| GAP-014 | Cascade behavior | JPA and SQL do not declare explicit cascade/soft-delete orchestration | Confirm deletion policy for Account/Doctor/Facility/Department | MEDIUM | entities and manual schema |
| GAP-015 | Schedule exceptions frontend | Backend has full exception APIs | Frontend BFF/UI not implemented | MEDIUM | `DoctorScheduleController.java:74-112` |
| GAP-016 | Doctor filter department | Not supported in current list API | Add Department filter if product requires it | LOW/MEDIUM | `DoctorRepository.java:36-94` |

## Business flow status

1. **Create Doctor Profile:** Implemented.
2. **Update Doctor Profile:** Implemented.
3. **Assign Doctor to Facility:** Implemented.
4. **Assign Doctor to Department:** Implemented only as combined Facility assignment and schedule Department.
5. **Assign Specialty:** Implemented by replacing specialties during profile create/update.
6. **Link Account:** Implemented and adds `ROLE_DOCTOR`.
7. **Doctor login:** Authentication uses linked Account role; source does not implement doctor login as a separate flow.
8. **Doctor self profile:** Implemented.
9. **Doctor facilities/services/schedules:** Implemented with scope/status filtering.
10. **Assignment/schedule exception UI:** Backend exists but frontend incomplete.

## AdminScope

### SYSTEM

Can list/manage all in-scope services. The create flow may assign multiple Facilities and Departments.

### ORGANIZATION

List queries and service methods restrict Doctors to facilities belonging to the actor organization. Account linking also requires target Account organization scope.

### FACILITY

List/detail/assignment/service operations require the Doctor to have an assignment in the actor Facility or reject it. Account linking requires matching organization and facility scopes.

Evidence:

- `AuthorizationService.java`
- `DoctorManagementService.ensureDoctorScope`
- `DoctorServiceManagementService.ensureDoctorScope`
- `DoctorScheduleManagementService.ensureDoctorScope`

No runtime API test is included in this audit. Static source and test evidence show the intended scope behavior.

## Database integrity

Implemented:

- Doctor code unique.
- Account ID unique for Doctor.
- Doctor specialty unique pair.
- Doctor service unique pair.
- Active assignment partial unique index.
- Foreign keys for Doctor, Facility, Department, Account, Specialty, FacilityService.
- Date/time/check constraints.

Not implemented or not verified:

- license-number uniqueness;
- explicit JPA cascade policy;
- SQL cascade behavior;
- automatic expired-assignment lifecycle;
- automatic Doctor deactivate cascade.

## Frontend/API coverage

Frontend already has:

- doctor profile list/create/update/status;
- schedule list/create/update/status;
- facility assignment list for Schedule setup;
- schedule page with real BFF forwarding.

Frontend does not have:

- account linking;
- assignment create/edit/status;
- doctor service management;
- schedule exception management;
- Department filter for Doctor list.

## Product Owner decisions required

1. Is license number a unique identifier and, if so, globally or regionally unique?
2. When a Doctor is deactivated, should assignments/services/schedules become inactive automatically or remain for audit/history?
3. Should account unlink remove `ROLE_DOCTOR` and prevent Doctor self access immediately?
4. Should changing Doctor account be allowed or only first-link plus unlink?
5. Should expired assignments stay ACTIVE historically or automatically become INACTIVE?
6. Should Doctor assignment allow only one active Department at a Facility or multiple Department assignments?
7. Is exact assignment duplicate prevention sufficient, or should overlapping date ranges be prohibited?
8. Should Doctor Service be removable or retained as status history?

## Final overall verdict

`PARTIALLY COMPLETE`

# Doctor Profile Backend Audit

## Scope and method

Audit read-only of Doctor Profile source from controller through DTO, service, repository, entity, authorization, and database schema. No runtime/Postman call was made.

## Verdict

Doctor Profile is **PARTIALLY IMPLEMENTED**.

Core CRUD, status, search/filter/pagination, specialties, and scoped account linking exist. Missing lifecycle/API coverage remains: assignment update, account unlink, doctor-service update/remove, license duplicate validation, department filtering, and stronger cascade/unlink behavior.

## Profile implementation

| Capability | Result | Evidence |
|---|---|---|
| Create | IMPLEMENTED | `POST /api/v1/admin/doctors`; `DoctorAdminController` calls `DoctorManagementService.create`; `DoctorRepository.existsByDoctorCodeIgnoreCase` prevents code duplicates. |
| Read list/detail | IMPLEMENTED | `GET /api/v1/admin/doctors` and `/{id}` call scoped list/get methods. |
| Update | IMPLEMENTED | `PUT /{id}` calls `DoctorManagementService.update`; update DTO includes immutable license number handling. |
| Change status | IMPLEMENTED | `PATCH /{id}/status` calls `changeStatus`. |
| Search | IMPLEMENTED | Name and doctor code contain search; stable implementation is in `DoctorRepository.findForAdministration`. |
| Filter | PARTIAL | Facility, specialty, and status filters exist. Department filter is **NOT FOUND** for Doctor list. |
| Pagination/sorting | IMPLEMENTED | Spring Pageable; only `fullName` sorting is accepted and the service adds stable `id` ascending order. |
| Account linking | IMPLEMENTED | `POST /{id}/account`; active account, no admin role, and uniqueness checks are enforced. |
| Duplicate doctor code | IMPLEMENTED | Case-insensitive uniqueness check in service plus database unique constraint. |
| Duplicate license number | NOT FOUND | `license_number` is not unique and no service/repository duplicate check exists. |

## Entity and persistence

`Doctor` is mapped to `doctors` and stores profile fields and `RecordStatus`; it has a one-to-one, unique `account_id` relation with `Account` (`Doctor.java:17-45`, `:114-121`). `doctor_code` is database unique. `license_number` is nullable and not unique.

The manual schema also has:

- `experience_years >= 0` check.
- UUID primary key.
- account foreign key and unique account ID.
- doctor-code unique constraint.
- index on status/full name.

See `V20261229_01__doctor_management.sql:11-28,135-137`.

## Validation

Create/update DTOs enforce:

- `doctorCode` 1-30 characters and `fullName` 1-150.
- `dateOfBirth` present or past.
- email format and maximum 254.
- phone pattern and maximum 30.
- license number maximum 100.
- qualification maximum 150.
- experience years minimum 0.

Evidence: `DoctorCreateRequest.java`, `DoctorUpdateRequest.java`.

Notably, `licenseNumber` can be duplicated because no rule exists. `gender` is a free string rather than a Java enum.

## Security and lifecycle

Every admin method calls `AuthorizationService.requireAdmin()`. `SYSTEM` scope can manage globally. `ORGANIZATION` scope is limited by doctor assignments and facility organization. `FACILITY` scope is limited to doctors assigned to that facility.

This is implemented both in repository query and service scope checks:

- `DoctorManagementService.list`
- `ensureDoctorScope`
- `ensureFacilityScope`
- `inCurrentScope`

Account linking enforces active account, rejects admin accounts, rejects cross-scope accounts, prevents relinking to a second account, and prevents linking an account already linked elsewhere. On successful initial link it adds `ROLE_DOCTOR` and saves the managed entities transactionally.

Evidence: `DoctorManagementService.java:213-260`.

## Gap conclusions

- No account unlink API or service method.
- No duplicate license-number rule.
- No dedicated Department filter in Doctor list.
- Changing Doctor status does not cascade to assignments, schedules, or services; dependent services remain responsible for activation checks.
- Frontend supports profile list/create/update/status but does not expose account linking or assignment lifecycle.

Final: **Doctor Profile = PARTIALLY IMPLEMENTED**.

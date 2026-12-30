# Doctor UI Integration Findings

## Doctor Profile and filters

PASS:

- Doctor list, search, Status filter, Facility filter, Specialty filter, sorting, pagination, create/edit, detail navigation, and status confirmation are implemented.
- Detail route is `/doctors/[id]`.
- Loading and error states are present.
- Empty states are present in tables.

Evidence:

- `frontend/src/components/doctors/doctors-page.tsx`
- `frontend/src/components/doctors/doctor-detail-page.tsx`
- `frontend/src/app/doctors/[id]/page.tsx`

## Assignment UI

PASS with INT-001:

- Department options are loaded using the selected Facility.
- Changing Facility clears Department ID and Department options.
- Submit requires Facility, Department, and startDate.
- endDate is optional and sent as `null`.
- Status change uses `assignment.id`.
- Confirmation is shown.
- Assignment content edit is absent because no Backend API exists.

No department from another Facility can remain in the submitted state after Facility change.

## Doctor Service UI

CONDITIONAL:

- Options come from real Facility Service APIs.
- Each option is a real FacilityService ID.
- Status and add mutation use real Doctor Service APIs.
- Duplicate and parent-status errors are returned by Backend.

Gaps:

- **UI-001 MEDIUM:** Facility IDs are collected from every assignment, including INACTIVE assignments.
- **UI-002 MEDIUM:** existing Doctor Service IDs are not excluded from the dropdown.

## Account linking

PASS:

- Account candidates come from Admin User API.
- Confirmation is required.
- Inactive, Admin, existing Doctor-role, and current linked accounts are excluded by UI.
- Backend remains authoritative for account scope and all rejected states.
- No unlink/change or role granting is performed in Frontend.

## Schedule UI

PASS:

- Doctor selection, schedule list, create, edit, status change, and confirmations remain implemented.
- Department is selected through the selected Doctor assignment.
- Schedule Exceptions have list/create/edit/delete and confirmation.

## Schedule Exception UI

PASS:

- Exact exception types are rendered.
- `DAY_OFF` clears times and schedule.
- `TIME_CHANGE` requires an existing schedule and times.
- `EXTRA_WORK` requires times and no schedule.
- Exception mutation calls real APIs and refreshes by retry key.
- Delete confirmation is present.
- No filter is fabricated; Backend has no filter query parameters.

## Loading, Error, and Mutation UX

PASS:

- Doctor list/detail/schedule pages have loading, error, empty, toast, dialog, and confirmation states.
- Mutations have saving/disabled states.
- Success mutation triggers data refresh.

LOW:

- Detail page retry should explicitly set loading state. It currently refreshes data and still has initial loading state.

## Navigation and responsive layout

PASS:

- Doctor Detail is linked from the list.
- Schedule page remains navigable from Sidebar.
- Main tables scroll horizontally and dialogs use responsive widths.

No static TypeScript or React-hook compile error remains in the implemented surfaces.

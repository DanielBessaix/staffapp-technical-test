# Spec Delta

## ADDED Requirements

### Requirement: List the tasks of the current establishment
`GET /api/tasks` SHALL answer `200 OK` with a page of the tasks of the current establishment only, each in the same
shape as a single task, for STAFF and MANAGER. Tasks of other establishments MUST never be listed.

#### Scenario: Staff lists the tasks of their campsite
- **WHEN** alice (STAFF, establishment 1) calls `GET /api/tasks`
- **THEN** the API answers `200 OK` with the tasks of establishment 1

#### Scenario: Manager lists the tasks of their campsite
- **WHEN** marc (MANAGER, establishment 1) calls `GET /api/tasks`
- **THEN** the API answers `200 OK` with the tasks of establishment 1

#### Scenario: Tasks of another establishment are never listed
- **GIVEN** establishment 2 has tasks
- **WHEN** alice (establishment 1) calls `GET /api/tasks` with or without filters
- **THEN** none of the tasks of establishment 2 is in the response

#### Scenario: Header of another establishment
- **WHEN** alice (establishment 1) calls `GET /api/tasks` with `X-ESTABLISHMENT-ID: 2`
- **THEN** the API answers `403 Forbidden`

#### Scenario: Unauthenticated call
- **WHEN** `GET /api/tasks` is called without a token
- **THEN** the API answers `401 Unauthorized`

### Requirement: Filter the tasks by day and by status
The optional `date` (ISO day) parameter SHALL keep the tasks of that day. The optional `status` parameter (`TODO`,
`IN_PROGRESS`, `DONE`) SHALL keep the tasks with that status, whatever their day. Both combine; without any filter all
tasks of the establishment are listed.

#### Scenario: Tasks of a day
- **WHEN** alice calls `GET /api/tasks?date=<today>`
- **THEN** only the tasks scheduled today are listed

#### Scenario: Tasks by status across days
- **GIVEN** an `IN_PROGRESS` task yesterday and an `IN_PROGRESS` task today
- **WHEN** alice calls `GET /api/tasks?status=IN_PROGRESS`
- **THEN** both tasks are listed, and no task with another status

#### Scenario: Day and status combined
- **WHEN** alice calls `GET /api/tasks?date=<today>&status=TODO`
- **THEN** only the `TODO` tasks scheduled today are listed

#### Scenario: No filter
- **WHEN** alice calls `GET /api/tasks`
- **THEN** all tasks of establishment 1 are listed, whatever their day or status

### Requirement: Sort and paginate the tasks
Tasks SHALL be sorted by day (most recent first), then room number, then id. The list SHALL be paginated with `page`
(from 0, default 0) and `size` (default 50, max 100), and the response SHALL give the page content, page number, size,
total number of tasks and total number of pages.

#### Scenario: Most recent day first, then room number
- **GIVEN** tasks on room 2 and room 1 today and on room 1 tomorrow
- **WHEN** alice calls `GET /api/tasks`
- **THEN** the tasks are listed as: room 1 tomorrow, room 1 today, room 2 today

#### Scenario: Second page
- **GIVEN** 3 tasks of establishment 1
- **WHEN** alice calls `GET /api/tasks?page=1&size=2`
- **THEN** the page contains the third task, with `totalElements` 3 and `totalPages` 2

#### Scenario: Default page size
- **WHEN** alice calls `GET /api/tasks` without `page` and `size`
- **THEN** the response has `page` 0 and `size` 50

### Requirement: List parameters are validated
An unknown `status`, a malformed `date`, a negative `page`, or a `size` below 1 or above 100 SHALL be rejected with
`400 Bad Request` and a problem-detail body naming the parameter.

#### Scenario: Unknown status
- **WHEN** alice calls `GET /api/tasks?status=CLEAN`
- **THEN** the API answers `400 Bad Request` with a problem detail mentioning `status`

#### Scenario: Malformed date
- **WHEN** alice calls `GET /api/tasks?date=24-12-2026`
- **THEN** the API answers `400 Bad Request` with a problem detail mentioning `date`

#### Scenario: Page size too large
- **WHEN** alice calls `GET /api/tasks?size=101`
- **THEN** the API answers `400 Bad Request` with a problem detail mentioning `size`

#### Scenario: Negative page
- **WHEN** alice calls `GET /api/tasks?page=-1`
- **THEN** the API answers `400 Bad Request` with a problem detail mentioning `page`

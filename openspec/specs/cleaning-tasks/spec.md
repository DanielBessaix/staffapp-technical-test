# cleaning-tasks Specification

## Purpose

Lets managers plan the cleaning of their campsite's accommodations for a given day, assign it to an employee and leave
instructions, while keeping each campsite's tasks invisible to the others.

## Requirements

### Requirement: Plan a cleaning task
`POST /api/tasks` with `roomId`, `date` (ISO day), optional `assigneeId` and optional `comment` (max 500
characters) SHALL create a task of the current establishment with status `TODO` and answer `201 Created` with a
`Location` header and the task. Only MANAGER is allowed.

#### Scenario: Manager plans an unassigned task
- **WHEN** marc (MANAGER, establishment 1) posts `{ "roomId": 1, "date": "<today>", "comment": "check the terrace" }`
- **THEN** the API answers `201 Created` with status `TODO`, no assignee, the comment, and `Location: /api/tasks/{id}`

#### Scenario: Manager plans and assigns right away
- **WHEN** marc posts `{ "roomId": 2, "date": "<tomorrow>", "assigneeId": 1 }` (alice)
- **THEN** the API answers `201 Created` with status `TODO` and alice as assignee

### Requirement: Only managers plan and assign
Planning a task or changing its assignee SHALL be rejected with `403 Forbidden` for a STAFF user, and nothing is
written.

#### Scenario: Staff tries to plan
- **WHEN** alice (STAFF) posts a valid task to `POST /api/tasks`
- **THEN** the API answers `403 Forbidden` and no task is created

#### Scenario: Staff tries to assign
- **WHEN** alice (STAFF) calls `PUT /api/tasks/{id}/assignee` on a task of establishment 1
- **THEN** the API answers `403 Forbidden` and the assignee is unchanged

### Requirement: Planning input is validated
A request with a missing `roomId` or `date`, a malformed date, a `date` before today (in the campsite's time zone) or a
`comment` over 500 characters SHALL be rejected with `400 Bad Request` and a problem-detail body naming the field.

#### Scenario: Missing date
- **WHEN** marc posts `{ "roomId": 1 }`
- **THEN** the API answers `400 Bad Request` with a problem detail mentioning `date`

#### Scenario: Date in the past
- **WHEN** marc posts a task for yesterday
- **THEN** the API answers `400 Bad Request`

#### Scenario: Comment too long
- **WHEN** marc posts a comment of 501 characters
- **THEN** the API answers `400 Bad Request`

### Requirement: Room and assignee belong to the current establishment
The `roomId` and `assigneeId` of a request SHALL reference a room and a staff member of the current establishment. A
reference to another establishment or to an unknown id MUST answer `404 Not Found` and create nothing.

#### Scenario: Room of another establishment
- **WHEN** marc (establishment 1) plans a task on room 11 (B01, establishment 2)
- **THEN** the API answers `404 Not Found` and no task is created

#### Scenario: Assignee of another establishment
- **WHEN** marc plans a task on room 1 assigned to claire (staff 4, establishment 2)
- **THEN** the API answers `404 Not Found` and no task is created

#### Scenario: Manager can be assigned
- **WHEN** marc plans a task on room 3 assigned to himself (staff 3)
- **THEN** the API answers `201 Created` with marc as assignee

### Requirement: One open task per room and day
A room SHALL NOT have two open (`TODO` or `IN_PROGRESS`) tasks for the same day. Planning a second one MUST answer
`409 Conflict` with a problem-detail body, including under concurrent requests. Tasks on other days, or alongside a
`DONE` task of the same day, are allowed.

#### Scenario: Duplicate open task on the same day
- **WHEN** marc plans room 4 for a day where room 4 already has a `TODO` task
- **THEN** the API answers `409 Conflict` and only one open task exists for that room and day

#### Scenario: Same room on another day
- **WHEN** marc plans room 4 for the next day while today's task is still `TODO`
- **THEN** the API answers `201 Created`

### Requirement: Assign a task later
`PUT /api/tasks/{id}/assignee` with `{ "assigneeId": <id or null> }` SHALL set, replace or remove the
assignee of a `TODO` task of the current establishment and answer `200 OK` with the task. Only MANAGER is allowed. A
task that is not `TODO` MUST answer `409 Conflict`.

#### Scenario: Assign an unassigned task
- **WHEN** marc assigns bob (staff 2) to an unassigned `TODO` task of establishment 1
- **THEN** the API answers `200 OK` with bob as assignee

#### Scenario: Unassign
- **WHEN** marc sends `{ "assigneeId": null }` on a `TODO` task assigned to bob
- **THEN** the API answers `200 OK` with no assignee

#### Scenario: Task of another establishment
- **WHEN** marc changes the assignee of a task of establishment 2
- **THEN** the API answers `404 Not Found` and the task is unchanged

#### Scenario: Assignee of another establishment
- **WHEN** marc assigns claire (establishment 2) to a task of establishment 1
- **THEN** the API answers `404 Not Found` and the task is unchanged

### Requirement: Read a task of the current establishment
`GET /api/tasks/{id}` SHALL answer `200 OK` with the task (id, room id and number, date, status, assignee id
and first name, comment, creation time) for STAFF and MANAGER of its establishment, and `404 Not Found` otherwise.

#### Scenario: Staff reads a task of their campsite
- **WHEN** alice reads a task of establishment 1
- **THEN** the API answers `200 OK` with the task

#### Scenario: Task of another establishment is hidden
- **WHEN** claire (establishment 2) reads a task of establishment 1 with `X-ESTABLISHMENT-ID: 2`
- **THEN** the API answers `404 Not Found`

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

### Requirement: Start a cleaning task
`POST /api/tasks/{id}/start`, without a body, SHALL move a `TODO` task of the current establishment to `IN_PROGRESS`,
record the server time as `startedAt` and answer `200 OK` with the task. The assignee is left unchanged.

#### Scenario: Staff starts their own task
- **GIVEN** a `TODO` task of establishment 1 planned for today and assigned to alice (STAFF)
- **WHEN** alice calls `POST /api/tasks/{id}/start` with `X-ESTABLISHMENT-ID: 1`
- **THEN** the API answers `200 OK` with status `IN_PROGRESS`, a `startedAt` time, `doneAt` null and alice as assignee

#### Scenario: Manager starts an unassigned task
- **GIVEN** an unassigned `TODO` task of establishment 1 planned for today
- **WHEN** marc (MANAGER, establishment 1) starts it
- **THEN** the API answers `200 OK` with status `IN_PROGRESS` and still no assignee

#### Scenario: Overdue task can still be started
- **GIVEN** a `TODO` task assigned to alice and planned for yesterday
- **WHEN** alice starts it
- **THEN** the API answers `200 OK` with status `IN_PROGRESS`

### Requirement: Complete a cleaning task
`POST /api/tasks/{id}/complete`, without a body, SHALL move an `IN_PROGRESS` task of the current establishment to
`DONE`, record the server time as `doneAt` (not before `startedAt`) and answer `200 OK` with the task.

#### Scenario: Staff completes their own task
- **GIVEN** an `IN_PROGRESS` task of establishment 1 assigned to alice
- **WHEN** alice calls `POST /api/tasks/{id}/complete`
- **THEN** the API answers `200 OK` with status `DONE`, its `startedAt` unchanged and a `doneAt` time

#### Scenario: Manager completes an employee's task
- **GIVEN** an `IN_PROGRESS` task of establishment 1 assigned to bob
- **WHEN** marc (MANAGER) completes it
- **THEN** the API answers `200 OK` with status `DONE` and bob still as assignee

### Requirement: Only the assignee or a manager moves a task
A MANAGER SHALL be able to start and complete any task of the current establishment. A STAFF member SHALL only start
and complete a task assigned to them; on an unassigned task or a colleague's task the API MUST answer
`403 Forbidden`, before any status check, and leave the task unchanged.

#### Scenario: Staff starts a colleague's task
- **GIVEN** a `TODO` task of establishment 1 assigned to alice
- **WHEN** bob (STAFF, establishment 1) starts it
- **THEN** the API answers `403 Forbidden` and the task stays `TODO` without `startedAt`

#### Scenario: Staff starts an unassigned task
- **GIVEN** an unassigned `TODO` task of establishment 1
- **WHEN** alice starts it
- **THEN** the API answers `403 Forbidden` and the task stays `TODO`

#### Scenario: Staff completes a colleague's task
- **GIVEN** an `IN_PROGRESS` task of establishment 1 assigned to alice
- **WHEN** bob completes it
- **THEN** the API answers `403 Forbidden` and the task stays `IN_PROGRESS` without `doneAt`

### Requirement: No shortcut in the task lifecycle
A task SHALL only go `TODO` -> `IN_PROGRESS` -> `DONE`. Completing a task that is not `IN_PROGRESS`, or starting a
task that is not `TODO`, MUST answer `409 Conflict` with a problem-detail body and leave the task unchanged.

#### Scenario: Complete a task that was never started
- **GIVEN** a `TODO` task assigned to alice
- **WHEN** alice completes it
- **THEN** the API answers `409 Conflict` and the task stays `TODO` without `doneAt`

#### Scenario: Start a task twice
- **GIVEN** an `IN_PROGRESS` task assigned to alice
- **WHEN** alice starts it again
- **THEN** the API answers `409 Conflict` and its `startedAt` is unchanged

#### Scenario: Restart a done task
- **GIVEN** a `DONE` task assigned to alice
- **WHEN** alice starts it
- **THEN** the API answers `409 Conflict` and the task stays `DONE`

#### Scenario: Complete a done task again
- **GIVEN** a `DONE` task assigned to alice
- **WHEN** marc completes it
- **THEN** the API answers `409 Conflict` and its `doneAt` is unchanged

### Requirement: A task cannot be started before its planned day
Starting a task planned for a day after today, in the campsite's time zone, MUST answer `409 Conflict` and leave the
task `TODO`, for STAFF and MANAGER alike.

#### Scenario: Start tomorrow's task today
- **GIVEN** a `TODO` task assigned to alice and planned for tomorrow
- **WHEN** alice starts it
- **THEN** the API answers `409 Conflict` and the task stays `TODO`

### Requirement: Task transitions are scoped to the current establishment
Starting or completing a task that does not belong to the current establishment, or an unknown task id, MUST answer
`404 Not Found`, before any role or status check, and leave the task unchanged. This holds for MANAGER too.

#### Scenario: Manager starts a task of another campsite
- **GIVEN** a `TODO` task of establishment 2 planned for today
- **WHEN** marc (MANAGER, establishment 1) starts it with `X-ESTABLISHMENT-ID: 1`
- **THEN** the API answers `404 Not Found` and the task stays `TODO`

#### Scenario: Staff of another campsite completes a task
- **GIVEN** an `IN_PROGRESS` task of establishment 1
- **WHEN** claire (STAFF, establishment 2) completes it with `X-ESTABLISHMENT-ID: 2`
- **THEN** the API answers `404 Not Found` and the task stays `IN_PROGRESS`

#### Scenario: Unknown task
- **WHEN** marc starts task id 999999
- **THEN** the API answers `404 Not Found`

### Requirement: Concurrent transitions of a task are rejected
When two requests change the same task at the same time, only one SHALL succeed; the other MUST answer
`409 Conflict` and the task MUST reflect a single transition.

#### Scenario: Two simultaneous starts
- **GIVEN** a `TODO` task assigned to alice
- **WHEN** alice and marc start it at the same time
- **THEN** one request answers `200 OK`, the other `409 Conflict`, and the task is `IN_PROGRESS` with one `startedAt`

### Requirement: Task responses expose the lifecycle timestamps
Every task response (plan, read, assign, start, complete) SHALL include `startedAt` and `doneAt`, each null until the
task reaches `IN_PROGRESS` or `DONE` respectively.

#### Scenario: A newly planned task has no lifecycle time
- **WHEN** marc plans a task
- **THEN** the `201 Created` response has `startedAt` and `doneAt` null

#### Scenario: Reading a done task
- **GIVEN** a task alice started then completed
- **WHEN** alice reads it with `GET /api/tasks/{id}`
- **THEN** the API answers `200 OK` with status `DONE`, `startedAt` and `doneAt`, `doneAt` not before `startedAt`

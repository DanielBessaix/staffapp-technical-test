# Spec Delta

## ADDED Requirements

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

# Spec Delta

## Purpose

Lets managers plan the cleaning of their campsite's accommodations for a given day, assign it to an employee and leave
instructions, while keeping each campsite's tasks invisible to the others.

## ADDED Requirements

### Requirement: Plan a cleaning task
`POST /api/cleaning-tasks` with `roomId`, `date` (ISO day), optional `assigneeId` and optional `comment` (max 500
characters) SHALL create a task of the current establishment with status `TODO` and answer `201 Created` with a
`Location` header and the task. Only MANAGER is allowed.

#### Scenario: Manager plans an unassigned task
- **WHEN** marc (MANAGER, establishment 1) posts `{ "roomId": 1, "date": "<today>", "comment": "check the terrace" }`
- **THEN** the API answers `201 Created` with status `TODO`, no assignee, the comment, and `Location: /api/cleaning-tasks/{id}`

#### Scenario: Manager plans and assigns right away
- **WHEN** marc posts `{ "roomId": 2, "date": "<tomorrow>", "assigneeId": 1 }` (alice)
- **THEN** the API answers `201 Created` with status `TODO` and alice as assignee

### Requirement: Only managers plan and assign
Planning a task or changing its assignee SHALL be rejected with `403 Forbidden` for a STAFF user, and nothing is
written.

#### Scenario: Staff tries to plan
- **WHEN** alice (STAFF) posts a valid task to `POST /api/cleaning-tasks`
- **THEN** the API answers `403 Forbidden` and no task is created

#### Scenario: Staff tries to assign
- **WHEN** alice (STAFF) calls `PUT /api/cleaning-tasks/{id}/assignee` on a task of establishment 1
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
`PUT /api/cleaning-tasks/{id}/assignee` with `{ "assigneeId": <id or null> }` SHALL set, replace or remove the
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
`GET /api/cleaning-tasks/{id}` SHALL answer `200 OK` with the task (id, room id and number, date, status, assignee id
and first name, comment, creation time) for STAFF and MANAGER of its establishment, and `404 Not Found` otherwise.

#### Scenario: Staff reads a task of their campsite
- **WHEN** alice reads a task of establishment 1
- **THEN** the API answers `200 OK` with the task

#### Scenario: Task of another establishment is hidden
- **WHEN** claire (establishment 2) reads a task of establishment 1 with `X-ESTABLISHMENT-ID: 2`
- **THEN** the API answers `404 Not Found`

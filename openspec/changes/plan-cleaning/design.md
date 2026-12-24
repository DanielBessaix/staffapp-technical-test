# Design

## Context

Depends on `enforce-tenant-claim`: `CurrentEstablishment.getId()` is verified against the token, and a
`ResourceNotFoundException` -> 404 `ProblemDetail` handler exists. `room` and `staff` both carry `establishment_id`.
No time zone is stored per establishment. Design follows the KISS rule of `AGENTS.md`: the simplest readable option
that still enforces the PO's rules.

## Goals / Non-Goals

**Goals:**
- The open-task rule enforced by the database, so it holds even under concurrent requests.
- A data model the next stories (list, start/done, hand-over) extend without migration rework.

**Non-Goals:**
- Status transitions, `last_cleaned_at`, PMS notification, listing/pagination (later changes).
- Deleting or rescheduling a task.
- Optimistic locking: added by the lifecycle change if concurrent updates of a task become a concern.

## Decisions

1. **Table `tasks`** (`V3__create_tasks.sql`), mapped by the `CleaningTask` entity with `@Table(name = "tasks")`:
   `id`, `establishment_id NOT NULL FK`, `room_id NOT NULL FK`, `assignee_id NULL FK -> staff`,
   `scheduled_on DATE NOT NULL`, `status VARCHAR(20) NOT NULL`, `comment VARCHAR(500)`, `created_at TIMESTAMPTZ NOT NULL`,
   `started_at`, `done_at TIMESTAMPTZ NULL`.
   Timestamps for start/done are created now so the lifecycle change only adds behaviour.
   **Status values** are enforced in two places that must stay in sync:
   - Java: the `TaskStatus` enum mapped with `@Enumerated(EnumType.STRING)`, so the code can only write a known value.
   - Database: a named constraint `CONSTRAINT ck_tasks_status CHECK (status IN ('TODO','IN_PROGRESS','DONE'))`, so a
     manual SQL write or a later bug cannot store anything else.
   Alternatives: a PostgreSQL `ENUM` type (adding a value needs `ALTER TYPE` and extra Hibernate mapping) or a lookup
   table with a FK (an extra table and join for three fixed values). Rejected as heavier for no gain (KISS). Adding a
   status later means a new migration that drops and recreates `ck_tasks_status`.
2. **Tenant ownership checked by the service, plain FKs in the schema.** The service loads the room and the assignee
   with lookups scoped by the current establishment (decision 6) before creating the task, so a foreign reference
   never reaches the database. Alternative: composite FKs `(room_id, establishment_id)` with extra unique keys on
   `room` and `staff`; stronger, but more schema for a guarantee the scoped lookups already give. Kept as a to-do.
3. **Open-task rule = partial unique index only**
   `uk_tasks_open_room_day ON tasks (room_id, scheduled_on) WHERE status IN ('TODO','IN_PROGRESS')`.
   No duplicate pre-check in Java: the service uses `saveAndFlush` and the exception handler maps a
   `DataIntegrityViolationException` on that constraint name to a 409 `ProblemDetail`. One rule, one place, and it is
   also race-safe. Alternative: Java pre-check + index, rejected as duplicated logic.
4. **Indexes for the next story**: `(establishment_id, scheduled_on)` and `(establishment_id, status)`.
5. **Package `task`**: `CleaningTask` entity (`ManyToOne LAZY` to `Room` and `Staff`, `@Enumerated(STRING)`
   `TaskStatus`), factory `CleaningTask.plan(...)` and intention method `assignTo(Staff | null)` that throws
   an `InvalidTaskStateException` (-> 409) unless `TODO`. Records `PlanCleaningTaskRequest`, `AssignTaskRequest`,
   `CleaningTaskResponse.from(task)`.
6. **Lookups are always scoped**: `RoomRepository.findByIdAndEstablishmentId`,
   `StaffRepository.findByIdAndEstablishmentId`, `CleaningTaskRepository.findByIdAndEstablishmentId`; any miss ->
   `ResourceNotFoundException` (404). Cross-tenant references answer 404, not 400/422, to avoid confirming existence.
7. **Roles**: `@PreAuthorize("hasRole('MANAGER')")` on the plan and assign service methods; `AccessDeniedException`
   keeps answering 403.
8. **"Today"**: an `app.time-zone` property (default `Europe/Paris`) and a `Clock` bean declared in
   `com.staffapp.housekeeping.ClockConfiguration` (root package: the clock is not task-specific); `date` before
   `LocalDate.now(clock)` -> 400. The bean keeps "today" testable: tests can override it with a fixed clock.
9. **Assignee endpoint**: `PUT /api/cleaning-tasks/{id}/assignee` with a nullable `assigneeId`, rather than a generic
   `PATCH`, to keep a single explicit intention.

## Risks / Trade-offs

- [Per-day rule lets a forgotten `IN_PROGRESS` task from yesterday coexist with today's task on the same room] ->
  accepted and written in NOTES.md (assumption); the "see the day's work" story can surface overdue open tasks.
- [Interpreting the PO's "never two open tasks" per day] -> deliberate choice to allow planning ahead; documented.
- [Single campsite time zone] -> acceptable for French campsites; a per-establishment zone is a to-do.
- [Constraint-name based 409 mapping is brittle] -> the name is defined in our migration and covered by the
  duplicate test.
- [The race path (two simultaneous plans) is not tested yet] -> guaranteed by the unique index; a concurrency test is
  deferred and listed as a to-do in NOTES.md.
- [A future bug could bypass the scoped lookups and link a task to another campsite's room or employee] -> every
  cross-tenant case has a 404 test; composite tenant FKs listed as a to-do in NOTES.md.
- [Last write wins on concurrent reassignments, without `@Version`] -> acceptable for a manager-only action; revisit
  in the lifecycle change.

## Migration Plan

Additive migration V3 only (new table and indexes). Rollback: drop `tasks`.

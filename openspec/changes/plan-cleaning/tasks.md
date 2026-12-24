# Tasks

Prerequisite: `enforce-tenant-claim` is applied (header checked against the token, 404 `ProblemDetail` handler).

## 1. Schema

- [x] 1.1 Add `V3__create_tasks.sql` (table `tasks` with plain FKs to `establishment`, `room` and `staff`, named `CHECK` constraint `ck_tasks_status` on status, partial unique index `uk_tasks_open_room_day`, indexes on `(establishment_id, scheduled_on)` and `(establishment_id, status)`); verify the application context starts with `ddl-auto: validate` via `./mvnw -B test -Dtest=RoomControllerTest`

## 2. Plan a task

- [x] 2.1 Write failing `task/TaskControllerTest` cases for planning: manager plans unassigned (201 + Location), plans assigned, assigns himself; staff -> 403; missing/malformed/past date and 501-char comment -> 400; room or assignee of establishment 2 -> 404; duplicate same room/day -> 409; same room next day -> 201
- [x] 2.2 Add `TaskStatus`, `Task` entity (`plan` factory), `TaskRepository`, scoped `StaffRepository.findByIdAndEstablishmentId`, `Clock` bean in `ClockConfiguration` (root package) with `app.time-zone`
- [x] 2.3 Add `PlanTaskRequest` / `TaskResponse` records, `TaskService.plan` (`@PreAuthorize` MANAGER, scoped lookups, `saveAndFlush`, no Java duplicate pre-check) and `POST /api/tasks`; map the unique-index violation and `InvalidTaskStateException` to 409 `ProblemDetail` in `web.ApiExceptionHandler`; verify the planning tests pass

## 3. Assign later and read

- [x] 3.1 Write failing tests: assign, reassign, unassign a `TODO` task -> 200; staff -> 403; task or assignee of establishment 2 -> 404; task `IN_PROGRESS` (seeded through the repository/JDBC) -> 409; `GET` by id as staff -> 200, from establishment 2 -> 404
- [x] 3.2 Implement `Task.assignTo`, `AssignTaskRequest`, `TaskService.assign` / `findById`, `PUT /api/tasks/{id}/assignee` and `GET /api/tasks/{id}`; verify `./mvnw -B test -Dtest=TaskControllerTest` passes

## 4. Wrap-up

- [x] 4.1 Draft notes for the developer's `NOTES.md` in `notes.md` in the session folder (never edit `NOTES.md`): assumptions (open = TODO/IN_PROGRESS per room per day, stale-task risk, past dates refused, any staff assignable, campsite time zone), the three endpoints, technical choices (KISS: tenant ownership checked by scoped lookups, open-task rule by the partial unique index only), to do (concurrency test for duplicate plans, composite tenant FKs, optimistic locking); verify it stays one page
- [x] 4.2 Run `./mvnw -B clean test` and verify the whole suite passes (report explicitly if Docker is unavailable)

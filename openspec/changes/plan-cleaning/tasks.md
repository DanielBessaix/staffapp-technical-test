# Tasks

Prerequisite: `enforce-tenant-claim` is applied (header checked against the token, 404 `ProblemDetail` handler).

## 1. Schema

- [ ] 1.1 Add `V3__create_tasks.sql` (table `tasks` with plain FKs to `establishment`, `room` and `staff`, named `CHECK` constraint `ck_tasks_status` on status, partial unique index `uk_tasks_open_room_day`, indexes on `(establishment_id, scheduled_on)` and `(establishment_id, status)`); verify the application context starts with `ddl-auto: validate` via `./mvnw -B test -Dtest=RoomControllerTest`

## 2. Plan a task

- [ ] 2.1 Write failing `task/CleaningTaskControllerTest` cases for planning: manager plans unassigned (201 + Location), plans assigned, assigns himself; staff -> 403; missing/malformed/past date and 501-char comment -> 400; room or assignee of establishment 2 -> 404; duplicate same room/day -> 409; same room next day -> 201
- [ ] 2.2 Add `TaskStatus`, `CleaningTask` entity (`plan` factory), `CleaningTaskRepository`, scoped `StaffRepository.findByIdAndEstablishmentId`, `Clock` bean in `ClockConfiguration` (root package) with `app.time-zone`
- [ ] 2.3 Add `PlanCleaningTaskRequest` / `CleaningTaskResponse` records, `CleaningTaskService.plan` (`@PreAuthorize` MANAGER, scoped lookups, `saveAndFlush`, no Java duplicate pre-check) and `POST /api/cleaning-tasks`; map the unique-index violation and `InvalidTaskStateException` to 409 `ProblemDetail` in `web.ApiExceptionHandler`; verify the planning tests pass

## 3. Assign later and read

- [ ] 3.1 Write failing tests: assign, reassign, unassign a `TODO` task -> 200; staff -> 403; task or assignee of establishment 2 -> 404; task `IN_PROGRESS` (seeded through the repository/JDBC) -> 409; `GET` by id as staff -> 200, from establishment 2 -> 404
- [ ] 3.2 Implement `CleaningTask.assignTo`, `AssignTaskRequest`, `CleaningTaskService.assign` / `findById`, `PUT /api/cleaning-tasks/{id}/assignee` and `GET /api/cleaning-tasks/{id}`; verify `./mvnw -B test -Dtest=CleaningTaskControllerTest` passes

## 4. Wrap-up

- [ ] 4.1 Update `NOTES.md`: assumptions (open = TODO/IN_PROGRESS per room per day, stale-task risk, past dates refused, any staff assignable, campsite time zone), the three endpoints, technical choices (KISS: tenant ownership checked by scoped lookups, open-task rule by the partial unique index only), to do (concurrency test for duplicate plans, composite tenant FKs, optimistic locking); verify it stays one page
- [ ] 4.2 Run `./mvnw -B clean test` and verify the whole suite passes (report explicitly if Docker is unavailable)

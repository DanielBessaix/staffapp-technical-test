# Tasks

Prerequisite: `plan-cleaning` is applied (it is on `develop`). All tests go in `task/TaskControllerTest`, which seeds
tasks through `JdbcTemplate`.

## 1. Schema and entity mapping

- [ ] 1.1 Make the `TaskControllerTest` seeding consistent with the coming constraints: give `insertTask` a
  `scheduledOn` parameter (keep an overload on `today`) and fill `started_at` for `IN_PROGRESS` / `DONE` and `done_at`
  for `DONE`; same for the inline `DONE` insert of "Plans a room again on a day its previous task is done"; verify
  `./mvnw -B test -Dtest=TaskControllerTest` still passes
- [ ] 1.2 Add `V4__add_task_lifecycle_constraints.sql` (`version BIGINT NOT NULL DEFAULT 0`, `ck_tasks_started_at`,
  `ck_tasks_done_at`, `ck_tasks_done_after_started`) and map `@Version version`, `startedAt`, `doneAt` on `Task`;
  verify the context starts with `ddl-auto: validate` and `./mvnw -B test -Dtest=TaskControllerTest` passes

## 2. Start a task

- [ ] 2.1 Write failing tests: alice starts her `TODO` task of today -> 200 `IN_PROGRESS` with `startedAt`, `doneAt`
  null; marc starts an unassigned task -> 200, no assignee; alice starts her task planned yesterday -> 200; bob starts
  alice's task -> 403 and still `TODO`; alice starts an unassigned task -> 403; start an `IN_PROGRESS` task -> 409
  with `detail`, `startedAt` unchanged; start a `DONE` task -> 409; alice starts her task planned tomorrow -> 409 and
  still `TODO`; marc starts a task of establishment 2 -> 404 and still `TODO`; unknown id -> 404; a planned task's
  `201` response has `startedAt` and `doneAt` null. Check unchanged state by reading the row with `JdbcTemplate`
- [ ] 2.2 Add `startedAt` / `doneAt` to `TaskResponse`, `Task.start(LocalDate today, Instant now)` throwing
  `InvalidTaskStateException`, `TaskService.start(establishmentId, taskId, Authentication)` (scoped lookup -> 404,
  manager-or-assignee check -> `AccessDeniedException`, then `start` with the `Clock`) and
  `POST /api/tasks/{id}/start`; verify the 2.1 tests and the whole `TaskControllerTest` pass

## 3. Complete a task

- [ ] 3.1 Write failing tests: alice completes her `IN_PROGRESS` task -> 200 `DONE`, `startedAt` unchanged, `doneAt`
  set; marc completes bob's task -> 200, bob still assignee; bob completes alice's task -> 403 and still
  `IN_PROGRESS`; complete a `TODO` task -> 409 and no `doneAt`; marc completes a `DONE` task -> 409, `doneAt`
  unchanged; claire completes a task of establishment 1 with header 2 -> 404 and still `IN_PROGRESS`; alice starts
  then completes a task through the API and `GET /api/tasks/{id}` returns `DONE` with `doneAt >= startedAt`
- [ ] 3.2 Add `Task.complete(Instant now)` (`doneAt = max(now, startedAt)`), `TaskService.complete` sharing the
  lookup and actor check of `start`, and `POST /api/tasks/{id}/complete`; verify the 3.1 tests and the whole
  `TaskControllerTest` pass

## 4. Concurrent transitions

- [ ] 4.1 Write a failing test: alice and marc start the same `TODO` task from two threads released together
  (`CountDownLatch`); assert the statuses are exactly one 200 and one 409 and the row is `IN_PROGRESS` with
  `version = 1`
- [ ] 4.2 Map `OptimisticLockingFailureException` to a 409 `ProblemDetail` in `web.ApiExceptionHandler`; verify the
  4.1 test passes repeatedly (`./mvnw -B test -Dtest=TaskControllerTest` three times)

## 5. Wrap-up

- [ ] 5.1 Log with the `finding` skill in `notes/finding.md`: role/actor 403 responses have no `ProblemDetail` body;
  verify the entry exists
- [ ] 5.2 Update `notes.md` in the session folder (never `NOTES.md`) for the developer: assumptions (assignee-or-manager,
  no self-claim, no start before the planned day, overdue tasks startable, hand-over not yet wired), the two endpoints
  with roles and status codes, technical choices (action endpoints, entity intention methods, actor check order
  404 -> 403 -> 409, `@Version`, DB `CHECK`s), to-dos (`started_by` / `done_by`, self-claim, hand-over); verify it
  stays one page
- [ ] 5.3 Run `./mvnw -B clean test` and verify the whole suite passes (report explicitly if Docker is unavailable)

## Workflow follow-up

- Propose the hand-over change, hooked on `Task.complete` with an after-commit PMS notification.

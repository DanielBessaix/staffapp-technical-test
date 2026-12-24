# Tasks

Prerequisite: `plan-cleaning` and `enforce-tenant-claim` are applied (task model, `/api/tasks`, tenant claim check).

## 1. Index for the status filter

- [x] 1.1 Add `V4__index_tasks_by_status_and_day.sql` (drop `idx_tasks_establishment_status`, create `idx_tasks_establishment_status_scheduled_on` on `(establishment_id, status, scheduled_on)`) and update `notes/DBDiagram.md` (indexes, migrations table, "Up to date with" V4); verify the context starts with `ddl-auto: validate` via `./mvnw -B test -Dtest=TaskControllerTest`

## 2. List, filter and isolate

- [x] 2.1 Write failing `TaskControllerTest` cases, seeding tasks of both establishments through `JdbcTemplate` (past days and `IN_PROGRESS`/`DONE` statuses included): alice (STAFF) and marc (MANAGER) list -> 200 with establishment 1 tasks only; tasks of establishment 2 absent with no filter, `date` and `status`; header 2 with alice's token -> 403; no token -> 401; `date` keeps that day only; `status=IN_PROGRESS` returns yesterday's and today's; `date` + `status` combined; no filter returns all days and statuses
- [x] 2.2 Add `TaskRepository.search` (fetch join on room and assignee, `IS NULL OR` filters, separate `countQuery`), `TaskService.list` (`@Transactional(readOnly = true)`, fixed sort `scheduledOn DESC, room.number ASC, id ASC`), `web.PageResponse<T>` and `GET /api/tasks`; verify the 2.1 tests pass

## 3. Sort, paginate and validate

- [x] 3.1 Write failing tests: order is room 1 tomorrow, room 1 today, room 2 today; `page=1&size=2` on 3 tasks -> third task, `totalElements` 3, `totalPages` 2; defaults `page` 0 and `size` 50; `status=CLEAN`, `date=24-12-2026`, `page=-1`, `size=0` and `size=101` -> 400 with a problem detail naming the parameter
- [x] 3.2 Add the page/size checks (`InvalidFieldException`) in `TaskService.list` and the `MethodArgumentTypeMismatchException` handler in `ApiExceptionHandler`; verify `./mvnw -B test -Dtest=TaskControllerTest` passes

## 4. Integration

- [x] 4.1 Run `./mvnw -B clean test` and verify the whole suite passes (report explicitly if Docker is unavailable)

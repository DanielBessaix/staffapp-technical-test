# Proposal

## Why

Tasks can be planned and assigned (`plan-cleaning`) but nobody can report progress: every task stays `TODO`. This is
the "Do the cleaning" user story: an employee or a manager marks a task as started, then as done, following the PO's
rule "a task is to do, then in progress, then done. No shortcut." It is also the prerequisite of the hand-over story,
which reacts to a task becoming `DONE`.

## What Changes

- `POST /api/tasks/{id}/start` moves a `TODO` task to `IN_PROGRESS` and records `startedAt`.
- `POST /api/tasks/{id}/complete` moves an `IN_PROGRESS` task to `DONE` and records `doneAt`.
- Who may act: a MANAGER on any task of their campsite; a STAFF member only on a task assigned to them (an unassigned
  task or a colleague's task answers 403).
- Strict lifecycle `TODO -> IN_PROGRESS -> DONE`: any other transition (skipping a step, going back, repeating one)
  answers 409. A task planned for a future day cannot be started yet (409).
- Tenant isolation: a task of another establishment answers 404, before any role or state check.
- Task responses expose `startedAt` and `doneAt` (additive, non-breaking).
- Concurrent updates of the same task are detected (optimistic locking) and the loser answers 409.
- New Flyway migration: a `version` column and `CHECK` constraints tying `started_at` / `done_at` to the status.

Out of scope: the hand-over (`room.last_cleaned_at` and the PMS notification) is a separate change that reacts to the
`DONE` transition; until it ships, finishing a task does not tell the reception. Also out of scope: recording who
started or finished a task, cancelling or reopening a task, listing tasks.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `cleaning-tasks`: adds the start and complete transitions, who may perform them, the strict lifecycle rules and the
  lifecycle timestamps in task responses. This change only adds requirements to it.

## Impact

- Code: `task` package (`Task.start` / `Task.complete` intention methods, `@Version`, `startedAt` / `doneAt` mapping,
  two service methods and endpoints, `TaskResponse` fields); `web.ApiExceptionHandler` maps optimistic locking
  failures to 409. The caller's identity comes from the JWT `sub` (username) compared with the assignee's username.
- Database: `V5__add_task_lifecycle_constraints.sql` (`version` column, status/timestamp `CHECK` constraints). The
  `started_at` and `done_at` columns already exist since `V3`.
- Tests: `TaskControllerTest` JDBC seeding helper must fill the timestamps required by the new constraints.
- API: two new endpoints and two new response fields, drafted in the session `notes.md` for the developer's
  `NOTES.md`.
- PMS: not touched by this change.

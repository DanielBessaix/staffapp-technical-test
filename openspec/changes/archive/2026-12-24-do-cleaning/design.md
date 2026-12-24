# Design

## Context

Builds on `plan-cleaning` (see its design): the `Task` entity with `TODO` / `IN_PROGRESS` / `DONE`, the
`InvalidTaskStateException` -> 409 and `ResourceNotFoundException` -> 404 mappings in `web.ApiExceptionHandler`,
tenant-scoped `TaskRepository.findByIdAndEstablishmentId`, and the campsite `Clock` bean. `V3` already created the
`started_at` and `done_at` columns, not mapped yet. `TenantFilter` guarantees the header matches the token's
`establishment_id`; the authentication name is the JWT `sub`, i.e. the staff `username` (unique). Assignments are
only possible while `TODO` (`Task.assignTo`), so the assignee is fixed once a task is started. KISS rule of
`AGENTS.md` applies.

## Goals / Non-Goals

**Goals:**
- The lifecycle rule lives in one place, the entity, and is backed by database constraints.
- Check order 404 (tenant) -> 403 (actor) -> 409 (state), so another campsite never learns anything about a task.
- Concurrent writes on a task (start/start, start/assign) cannot both win.
- `complete` is the single place a task becomes `DONE`, so the hand-over change can hook onto it.

**Non-Goals:**
- Hand-over (`last_cleaned_at`, PMS), auditing who started/finished, cancel/reopen, claiming an unassigned task.

## Decisions

1. **Action endpoints** `POST /api/tasks/{id}/start` and `POST /api/tasks/{id}/complete`, no body, `200 OK` with
   the `TaskResponse`. One explicit intention per URL, nothing to validate, consistent with
   `PUT /api/tasks/{id}/assignee`. `POST` because repeating the call is not idempotent (it answers 409).
   Alternative: `PATCH /api/tasks/{id}` with `{ "status": ... }`; rejected: it invites arbitrary transitions and
   needs body validation for a rule the URL already expresses.
2. **Intention methods on `Task`**: `start(LocalDate today, Instant now)` and `complete(Instant now)`. `start` throws
   `InvalidTaskStateException` unless `TODO`, or if `scheduledOn` is after `today`; `complete` throws it unless
   `IN_PROGRESS`. Both set the matching timestamp; `complete` uses `max(now, startedAt)` so a clock step back can
   never break the `done_at >= started_at` constraint. The planned-day rule answers 409 (resource state forbids it
   now), not 400: the request itself is well-formed.
3. **Actor check in the service, not in `@PreAuthorize`**: it depends on the loaded task. `TaskService.start/complete
   (establishmentId, taskId, Authentication caller)`: load with the scoped lookup (404), then allow if the caller has
   `ROLE_MANAGER` or the task's assignee username equals `caller.getName()`, else throw `AccessDeniedException`
   (-> 403, like the existing `@PreAuthorize` rejections). The controller receives `Authentication` as a method
   argument. Comparing usernames avoids a staff lookup; it is safe because the task is already scoped to the
   caller's verified establishment and usernames are unique. Alternatives: a `@PreAuthorize("@taskSecurity...")`
   bean (a second, separately-scoped query, harder to read) or `@PostAuthorize` (would run after the state change);
   both rejected.
4. **Optimistic locking** with `@Version Long version` on `Task` (new column). A stale write raises Spring's
   `OptimisticLockingFailureException` at flush/commit, inside the service proxy; `ApiExceptionHandler` maps it to a
   409 `ProblemDetail` ("The task was changed meanwhile, reload it"). It covers every write on a task (start,
   complete, assign) uniformly, as anticipated by `plan-cleaning`. Alternative: `PESSIMISTIC_WRITE` lock on the
   transition lookups; no migration, but it only protects the paths that remember to lock (not `assign`).
5. **Migration `V5__add_task_lifecycle_constraints.sql`**:
   - `version BIGINT NOT NULL DEFAULT 0`;
   - `ck_tasks_started_at CHECK ((status = 'TODO') = (started_at IS NULL))`;
   - `ck_tasks_done_at CHECK ((status = 'DONE') = (done_at IS NOT NULL))`;
   - `ck_tasks_done_after_started CHECK (done_at IS NULL OR done_at >= started_at)`.
   The status/timestamp consistency then holds even for a manual SQL write.
6. **Timestamps** from the `Clock` bean, truncated to microseconds like `plan`, so the response equals a later read.
   "Today" is `LocalDate.now(clock)` (campsite time zone).
7. **`TaskResponse`** gains `startedAt` and `doneAt` (additive JSON fields, no client break).

## Risks / Trade-offs

- [A STAFF member cannot start an unassigned task: a manager must assign it first] -> PO wording ("assignee handles
  their task") chosen deliberately; self-claiming listed as a to-do.
- [Who actually started/finished (e.g. a manager on behalf of an employee) is not recorded] -> to-do (`started_by`,
  `done_by`) for the developer's notes.
- [`DONE` does not update `last_cleaned_at` nor notify the PMS until the hand-over change ships] -> keep both changes
  in the same release; flagged in the notes.
- [The 403 from `AccessDeniedException` has no `ProblemDetail` body] -> same as the existing role rejections; logged
  as a finding, not fixed here.
- [Concurrency test relies on two parallel MockMvc requests] -> assert the multiset `{200, 409}` and the final state,
  which hold for every interleaving (serialized: state 409; overlapped: version 409).
- [V5 `CHECK`s fail on existing rows `IN_PROGRESS` / `DONE` without timestamps] -> no endpoint could produce such rows
  before this change; only test seeding does, and its helper is updated first.

## Migration Plan

Deploy V5 (additive column and constraints) with the code. Rollback: drop the three constraints and the
`version` column in a new migration; endpoints simply disappear with the previous code.

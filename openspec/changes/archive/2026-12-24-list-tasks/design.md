# Design

## Context

`plan-cleaning` delivered the `Task` entity (table `tasks`, `LAZY` relations to `Room` and `Staff`), `TaskResponse`
(which reads the room number and the assignee's first name) and `TaskController` on `/api/tasks`.
`enforce-tenant-claim` makes `CurrentEstablishment.getId()` trustworthy (header checked against the token claim,
mismatch -> 403). `ApiExceptionHandler` answers validation errors as a `ProblemDetail` with an `errors` list
(`"<field>: <message>"`); query-parameter conversion errors are not handled yet. V3 is applied and cannot be edited:
it has indexes `(establishment_id, scheduled_on)` and `(establishment_id, status)`. KISS rule of `AGENTS.md` applies.

## Goals / Non-Goals

**Goals:**
- One SQL query for the page content (no N+1 on room and assignee) and one count query, whatever the filters.
- Each filter combination served by an index, including its sort, at high-season volume.

**Non-Goals:**
- Keyset (cursor) pagination, assignee/room filters, a "mine" shortcut.
- Changing `TaskResponse`: list items keep the shape of a single task.

## Decisions

1. **Endpoint**: `GET /api/tasks` on the existing `TaskController`, query parameters `date` (`LocalDate`, ISO),
   `status` (`TaskStatus`), `page`, `size`. No `@PreAuthorize`: both roles read. Tenant scope comes from
   `CurrentEstablishment.getId()` passed to the service, as for the other task endpoints.
2. **Offset pagination**: `page` from 0 (default 0), `size` default 50, max 100. Out-of-range values are rejected by
   the service with `InvalidFieldException` (-> 400 naming the parameter) rather than silently clamped, so a client bug
   is visible. Alternatives: Spring's `Pageable` argument resolver (silently clamps and accepts arbitrary `sort`
   parameters, which would allow sorting on any property) and keyset pagination (no total count, custom cursor, hard
   with a sort on a joined column). Both rejected; keyset is the upgrade path if deep history pages become slow.
3. **Fixed sort**: `scheduledOn DESC, room.number ASC, id ASC`, built in the service as a `Sort` with a `PageRequest`.
   The `id` tie-breaker keeps pages stable. The client cannot choose the sort.
4. **One query with a fetch join** in `TaskRepository`:
   `SELECT t FROM Task t JOIN FETCH t.room r LEFT JOIN FETCH t.assignee WHERE t.establishment.id = :establishmentId
   AND (CAST(:date AS LocalDate) IS NULL OR t.scheduledOn = :date) AND (:status IS NULL OR t.status = :status)`, with
   an explicit `countQuery` without fetch (a fetch join cannot be counted). Optional filters as `IS NULL OR` keep a
   single readable query instead of four derived methods or a `Specification`. The driver sends a `LocalDate`
   parameter untyped, so PostgreSQL cannot type `? IS NULL`: the date is cast explicitly (the status is bound as text
   and needs no cast). This was preferred over falling back to a `Specification`, which would need extra code to skip
   the fetch joins in the count query.
5. **Response**: a generic `web.PageResponse<T>(List<T> content, int page, int size, long totalElements, int
   totalPages)` record with `from(Page<T>)`. Serializing Spring's `Page` directly is discouraged by Spring Data (its
   JSON shape is not stable) and would expose internals such as `pageable` and `sort`.
6. **Query-parameter errors**: `ApiExceptionHandler` handles `MethodArgumentTypeMismatchException` and answers
   `400` with `errors: ["<parameter>: invalid value"]`, the same shape as body errors, without exposing Java types or
   the rejected value.
7. **Index (V4)**: `V4__index_tasks_by_status_and_day.sql` drops `idx_tasks_establishment_status` and creates
   `idx_tasks_establishment_status_scheduled_on ON tasks (establishment_id, status, scheduled_on)`. The status-only
   filter then reads tasks already ordered by day instead of sorting a whole status history (DONE grows every day).
   `(establishment_id, scheduled_on)` keeps serving the day filter and the unfiltered list. The new index is a superset
   of the old one, so dropping it loses nothing.

## Risks / Trade-offs

- [Offset pagination: tasks planned while browsing can shift a row to the next page] -> acceptable for a work list
  refreshed often; keyset kept as a to-do.
- [Count query on every call] -> cheap with the tenant-scoped indexes at a few thousand tasks per campsite.
- [Deep pages of the full history get slower (OFFSET)] -> the usual views are one day or the open statuses; keyset if
  needed.
- [Room number is a `VARCHAR`, sorted as text ("A10" before "A2")] -> matches the room list order; natural sorting
  is out of scope.
- [`IS NULL OR` filters may prevent PostgreSQL from choosing the best index on generic plans] -> volumes are small per
  tenant; a `Specification` building only the present predicates is the fallback.

## Migration Plan

V4 is additive in effect (the dropped index is covered by the new one). Rollback: recreate
`idx_tasks_establishment_status` and drop the new index.

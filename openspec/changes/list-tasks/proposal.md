# Proposal

## Why

Employees and managers can plan and read a single cleaning task, but cannot see the work of their campsite. This is the
"See the day's work" user story: list the tasks of the current campsite for a given day or by status, at high-season
volume (several hundred tasks a day). It builds on `plan-cleaning` and `enforce-tenant-claim`.

## What Changes

- `GET /api/tasks` (STAFF and MANAGER) lists the tasks of the current establishment, with optional, combinable filters:
  - `date` (ISO day): the tasks of that day;
  - `status` (`TODO`, `IN_PROGRESS`, `DONE`): across all days, so overdue open tasks show up;
  - no filter: all the tasks of the establishment.
- Results are sorted by day (most recent first), then room number, then id, and paginated (`page` from 0, `size`
  default 50, max 100) with the total count.
- Invalid query parameters (unknown status, malformed date, negative page, size out of range) answer `400` with the
  same problem-detail body as the other validation errors.
- New Flyway migration replacing the `(establishment_id, status)` index with `(establishment_id, status, scheduled_on)`
  so the status filter and its sort are served by one index.

Out of scope: keyset (cursor) pagination, filtering by assignee or room, start/done transitions.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `cleaning-tasks`: adds listing the tasks of the current establishment by day and/or status, with pagination.

## Impact

- Code: `task` package (repository query loading room and assignee in one query, service and controller method), a
  generic paged response record and a query-parameter error handler in `web`.
- Database: `V4__index_tasks_by_status_and_day.sql`; `notes/DBDiagram.md` updated in the same commit.
- API: one new endpoint.
- PMS: not touched.

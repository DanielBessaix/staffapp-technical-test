# Proposal

## Why

Managers have no way to plan the cleaning of their campsite's accommodations. This is the first user story of the
housekeeping feature ("Plan the cleaning") and the foundation the other stories (see the day's work, do the cleaning,
hand over the accommodation) build on. It depends on `enforce-tenant-claim`, which makes the current establishment
trustworthy.

## What Changes

- New cleaning task resource: a room of the current establishment, a planned day, an optional assignee, an optional
  comment, a status (`TODO`, `IN_PROGRESS`, `DONE`) created as `TODO`.
- `POST /api/cleaning-tasks` (MANAGER only) plans a task, with or without an assignee.
- `PUT /api/cleaning-tasks/{id}/assignee` (MANAGER only) assigns, reassigns or unassigns a task that is still `TODO`.
- `GET /api/cleaning-tasks/{id}` (STAFF and MANAGER) reads one task of the current establishment.
- Rule "never two open tasks on the same accommodation", interpreted as one open (`TODO` or `IN_PROGRESS`) task per
  room **per day**, enforced by the database; a duplicate answers 409.
- New Flyway migration for the table, constraints and indexes.

Out of scope (later changes): listing tasks by day/status, start/done transitions, `last_cleaned_at` and PMS
notification. The status column is created now so the open-task rule can be enforced from day one.

## Capabilities

### New Capabilities

- `cleaning-tasks`: planning, assigning and reading the cleaning tasks of an establishment's accommodations. Later
  stories extend this capability with listing, lifecycle transitions and hand-over.

### Modified Capabilities

None.

## Impact

- Code: new package `com.staffapp.housekeeping.task` (entity, repository, service, controller, DTOs); a scoped lookup on
  `StaffRepository`; reuses the 404 handling from `enforce-tenant-claim`.
- Database: `V3__create_tasks.sql` (table `tasks`, foreign keys, status check, partial unique index, indexes).
- API: three new endpoints, documented in `NOTES.md`.
- PMS: not touched by this change.

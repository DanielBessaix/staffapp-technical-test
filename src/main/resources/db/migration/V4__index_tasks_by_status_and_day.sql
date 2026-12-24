-- The status filter lists tasks across days, most recent first: one index serves both the filter and the sort.
-- It covers (establishment_id, status), so the former index is redundant.
DROP INDEX idx_tasks_establishment_status;

CREATE INDEX idx_tasks_establishment_status_scheduled_on ON tasks (establishment_id, status, scheduled_on);

-- Optimistic locking: concurrent writes on a task cannot both win
ALTER TABLE tasks ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

-- A task has a start time once it left TODO, and a done time only when DONE, never before its start
ALTER TABLE tasks
    ADD CONSTRAINT ck_tasks_started_at CHECK ((status = 'TODO') = (started_at IS NULL)),
    ADD CONSTRAINT ck_tasks_done_at CHECK ((status = 'DONE') = (done_at IS NOT NULL)),
    ADD CONSTRAINT ck_tasks_done_after_started CHECK (done_at IS NULL OR done_at >= started_at);

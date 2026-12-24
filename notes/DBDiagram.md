# Database diagram

Current PostgreSQL schema, built from the Flyway migrations in
[db/migration](../src/main/resources/db/migration). Up to date with **V4**.

Keep this file in sync: every new migration that changes the schema must update the diagram, the constraints list and
the "Up to date with" version above in the same commit.

```mermaid
erDiagram
    establishment ||--o{ room : "owns"
    establishment ||--o{ staff : "employs"
    establishment ||--o{ tasks : "owns"
    room ||--o{ tasks : "is cleaned by"
    staff |o--o{ tasks : "is assigned"

    establishment {
        BIGINT id PK "identity"
        VARCHAR(100) name "NOT NULL"
    }

    room {
        BIGINT id PK "identity"
        VARCHAR(10) number "NOT NULL, UK with establishment_id"
        VARCHAR(20) type "NOT NULL"
        BIGINT establishment_id FK "NOT NULL, UK with number"
        TIMESTAMPTZ last_cleaned_at "nullable"
    }

    staff {
        BIGINT id PK "identity"
        VARCHAR(50) username UK "NOT NULL, unique across establishments"
        VARCHAR(50) first_name "NOT NULL"
        VARCHAR(20) role "NOT NULL"
        BIGINT establishment_id FK "NOT NULL"
    }

    tasks {
        BIGINT id PK "identity"
        BIGINT establishment_id FK "NOT NULL"
        BIGINT room_id FK "NOT NULL"
        BIGINT assignee_id FK "nullable, references staff"
        DATE scheduled_on "NOT NULL"
        VARCHAR(20) status "NOT NULL, TODO / IN_PROGRESS / DONE"
        VARCHAR(500) comment "nullable"
        TIMESTAMPTZ created_at "NOT NULL"
        TIMESTAMPTZ started_at "nullable"
        TIMESTAMPTZ done_at "nullable"
    }
```

## Constraints and indexes

| Table   | Name                                          | Definition                                                                          | Purpose                                                       |
|---------|-----------------------------------------------|-------------------------------------------------------------------------------------|---------------------------------------------------------------|
| `room`  | `uk_room_establishment_number`                | `UNIQUE (establishment_id, number)`                                                 | One room number per establishment; also serves tenant filters |
| `staff` | `staff_username_key`                          | `UNIQUE (username)`                                                                 | Username unique across all establishments                     |
| `staff` | `idx_staff_establishment`                     | `INDEX (establishment_id)`                                                          | Tenant-scoped staff lookups                                   |
| `tasks` | `ck_tasks_status`                             | `CHECK (status IN ('TODO', 'IN_PROGRESS', 'DONE'))`                                 | Only known statuses                                           |
| `tasks` | `uk_tasks_open_room_day`                      | `UNIQUE INDEX (room_id, scheduled_on) WHERE status IN ('TODO', 'IN_PROGRESS')`      | One open task per room and day (API answers 409)              |
| `tasks` | `idx_tasks_establishment_scheduled_on`        | `INDEX (establishment_id, scheduled_on)`                                            | Tasks of a day and the unfiltered list, sorted by day         |
| `tasks` | `idx_tasks_establishment_status_scheduled_on` | `INDEX (establishment_id, status, scheduled_on)`                                    | Tasks by status across days, sorted by day                    |

## Migrations

| Version | File                                                                                                        | Change                                                                                   |
|---------|-------------------------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------|
| V1      | [V1__create_schema.sql](../src/main/resources/db/migration/V1__create_schema.sql)                           | Create `establishment`, `room`, `staff`                                                  |
| V2      | [V2__insert_demo_data.sql](../src/main/resources/db/migration/V2__insert_demo_data.sql)                     | Demo data only, no schema change                                                         |
| V3      | [V3__create_tasks.sql](../src/main/resources/db/migration/V3__create_tasks.sql)                             | Create `tasks` with its status check, open-task unique index and tenant indexes          |
| V4      | [V4__index_tasks_by_status_and_day.sql](../src/main/resources/db/migration/V4__index_tasks_by_status_and_day.sql) | Replace `idx_tasks_establishment_status` by `idx_tasks_establishment_status_scheduled_on` |

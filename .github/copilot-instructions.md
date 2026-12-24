# Copilot instructions — Housekeeping API (StaffApp technical test)

Multi-tenant REST API managing the housekeeping tasks of campsites. Read [`candidate-brief.md`](../candidate-brief.md)
for the functional need and [`README.md`](../README.md) for setup. `NOTES.md` at the root (one page maximum, five
sections defined by the brief) is written by the developer only: never create or edit it. Keep your own notes
(decisions, assumptions, open points the developer may reuse) in `notes.md` in your session folder, outside the
repository, never committed.

## Stack

- Java 21, Spring Boot 4.1 (Web MVC, Data JPA, Validation, Security OAuth2 resource server), Maven wrapper.
- PostgreSQL 17, schema managed by Flyway only (`spring.jpa.hibernate.ddl-auto: validate`).
- Tests: JUnit 5, Spring Boot Test, MockMvc, Spring Security Test, Testcontainers (requires Docker).
- springdoc-openapi, served only with the `dev` profile.

## Commands

Always use the wrapper (`./mvnw`, or `mvnw.cmd` on Windows), never a global `mvn`.

```bash
./mvnw -B clean test                                  # full test suite, Testcontainers starts PostgreSQL
./mvnw -B test -Dtest=RoomControllerTest              # a single test class
docker compose up -d postgres                         # local PostgreSQL on port 5433
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev # API on :8080, Swagger UI on /swagger.html
docker compose run --rm test                          # tests without a local JDK
```

Run the tests before declaring a change done. If Docker is unavailable, say so explicitly instead of skipping tests.

## Layout

Package by feature under `com.staffapp.housekeeping`: `establishment`, `room`, `staff`, `pms`, `security`, `tenant`,
`dev`. A new feature gets its own package (e.g. `task`) containing its entity, repository, service, controller and
DTOs. Keep classes package-private unless another package needs them.

## Code conventions

- Constructor injection with `private final` fields; no field injection, no Lombok.
- JPA entities: `protected` no-arg constructor, getters, no public setters; state changes go through intention-revealing
  methods. `@Enumerated(EnumType.STRING)`, `FetchType.LAZY` on `@ManyToOne`.
- API DTOs are Java `record`s (`XxxRequest`, `XxxResponse` with a static `from(entity)` factory). Never expose entities.
- Services own transactions: `@Transactional` on writes, `@Transactional(readOnly = true)` on reads.
- Validate input with Bean Validation (`@Valid` + constraints on request records).
- Map errors to proper HTTP status codes (400, 401, 403, 404, 409) with a consistent body (prefer `ProblemDetail`);
  never let a generic `RuntimeException` become a 500.
- Times are `Instant` / `TIMESTAMP WITH TIME ZONE`; business days are `LocalDate`.
- Javadoc only where it adds meaning; English everywhere.

## Security and multi-tenancy — non-negotiable

- Every `/api/**` call is authenticated by an HS256 JWT carrying `sub` (username), `establishment_id` and `role`
  (`STAFF` / `MANAGER`, exposed as `ROLE_STAFF` / `ROLE_MANAGER`).
- The current establishment is read by `TenantFilter` from `X-ESTABLISHMENT-ID` and exposed by
  `CurrentEstablishment.getId()`. It must match the token's `establishment_id` claim.
- Every query on tenant-owned data (rooms, staff, tasks…) must be scoped by the current establishment, including
  lookups by id: a resource of another establishment must answer 404, never leak.
- Referenced entities in a request (room, assignee…) must belong to the current establishment.
- Role checks with `@PreAuthorize("hasRole('MANAGER')")` (method security is enabled).
- Known gaps in the inherited code — do not copy these patterns, fix or flag them: the header is not compared with the
  token claim, and `RoomService.findById` is not scoped by establishment.
- The JWT secret in `application.yml` is a dev-only value shared with `TestJwtFactory`; never add real secrets.

## Database

- Schema changes only through new Flyway files `src/main/resources/db/migration/V{n}__{snake_case_description}.sql`.
  Never edit an existing migration.
- Enforce business invariants in the database too (FKs, `NOT NULL`, `CHECK`, partial unique indexes) and index the
  columns used by tenant-scoped filters.

## PMS

`PmsClient.notifyRoomCleaned` tells reception a room is ready. Only notify after the state change is committed
(e.g. `@TransactionalEventListener(phase = AFTER_COMMIT)`), and never notify for a change that was rolled back.

## Tests

- Integration tests: `@SpringBootTest` + `@AutoConfigureMockMvc` + `@Import(TestcontainersConfiguration.class)`.
- Authenticate with `TestJwtFactory.token("alice")` and send `TenantFilter.ESTABLISHMENT_HEADER`; use `DemoData` ids.
- Demo users: alice, bob (STAFF, est. 1), marc (MANAGER, est. 1), claire (STAFF, est. 2), nina (MANAGER, est. 2).
- Every business or security rule gets a test, and every forbidden case (wrong role, other establishment, invalid
  transition, duplicate open task) gets its own rejection test. Name tests as behaviour with `@DisplayName`.
- Prefer TDD: write the failing test first.

## Git

Git flow: `develop`, `feature/*`, `fix/*`, `chore/*` branches. Small commits with an imperative, descriptive subject
("Add the cleaning task entity and migration").

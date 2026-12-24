# Findings

Things noticed while working, to handle later. Newest at the bottom.

## 2026-12-24 — Upgrade from Java 21 to Java 25 (LTS)

- **Category**: Tech debt
- **Where**: [pom.xml](../pom.xml#L21), [Dockerfile](../Dockerfile#L2), [docker-compose.yml](../docker-compose.yml#L30),
  [copilot-setup-steps.yml](../.github/workflows/copilot-setup-steps.yml#L29)
- **Status**: open

The project targets Java 21 but can move to Java 25 easily: Spring Boot 4.1 and Maven 3.9.14 (wrapper) support it, and
the code uses no deprecated or removed APIs. Checked on 2026-12-24 with local Temurin 25: `./mvnw -B clean test
-Djava.version=25` passes (3/3 tests, bytecode major version 69). Only warning: Mockito self-attaches its agent,
which future JDKs will block (already true on 21).

**Possible action**: change `java.version` to `25` in [pom.xml](../pom.xml#L21); `eclipse-temurin:21-jdk` / `21-jre`
to `25-jdk` / `25-jre` in [Dockerfile](../Dockerfile#L2) (lines 2 and 15) and
[docker-compose.yml](../docker-compose.yml#L30); `java-version: '25'` in
[copilot-setup-steps.yml](../.github/workflows/copilot-setup-steps.yml#L25) (lines 25 and 29); "Java 21" in
[README.md](../README.md#L10) and [copilot-instructions.md](../.github/copilot-instructions.md#L9). Optionally
configure Mockito as a `-javaagent` in Surefire to remove the warning.

## 2026-12-24 — Role and actor 403 responses have no ProblemDetail body

- **Category**: Security
- **Where**: [TaskService.java](../src/main/java/com/staffapp/housekeeping/task/TaskService.java#L97),
  [ApiExceptionHandler.java](../src/main/java/com/staffapp/housekeeping/web/ApiExceptionHandler.java#L23)
- **Status**: open

A `@PreAuthorize` rejection (e.g. a STAFF member planning a task) or the actor check of `start` / `complete` (a STAFF
member acting on a task not assigned to them) throws an `AccessDeniedException` that `ApiExceptionHandler` does not
handle: Spring Security answers 403 with an empty body, unlike the 400/404/409 `ProblemDetail` responses. Clients get
no consistent error body to display.

**Possible action**: map `AccessDeniedException` to a 403 `ProblemDetail` with a generic detail (or configure the
security `AccessDeniedHandler` to write one), and assert the body in the existing 403 tests.

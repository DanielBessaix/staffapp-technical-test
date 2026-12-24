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

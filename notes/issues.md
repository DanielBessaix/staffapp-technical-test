# Issues

Issues found in the inherited code, to handle later. Ordered by severity (🔴 critical, 🟠 high, 🟡 medium).

## 2026-12-24 — 🔴 Cross-tenant read through the establishment header

- **Category**: Security
- **Where**: [TenantFilter.java](../src/main/java/com/staffapp/housekeeping/tenant/TenantFilter.java#L28)
- **Status**: fixed (enforce-tenant-claim)

`TenantFilter` trusts `X-ESTABLISHMENT-ID` and never compares it with the JWT `establishment_id` claim. Evidence: alice
(establishment 1) with header `2` gets **200** with La Plage's rooms B01–B10.

**Possible action**: reject the request with 403 when the header does not match the token's `establishment_id` claim
(run the check after authentication), and add a rejection test.

## 2026-12-24 — 🔴 IDOR on GET /api/rooms/{id}

- **Category**: Security
- **Where**: [RoomService.java](../src/main/java/com/staffapp/housekeeping/room/RoomService.java#L30)
- **Status**: fixed (enforce-tenant-claim)

`RoomService.findById` looks the room up by id only and ignores the current establishment (IDOR, an insecure direct
object reference). Evidence: alice → `/api/rooms/15` (B05, establishment 2) → **200**.

**Possible action**: use a repository method scoped by establishment (`findByIdAndEstablishmentId`) and answer 404 for
a room of another establishment. Add a test.

## 2026-12-24 — 🟠 Unknown id returns 500 instead of 404

- **Category**: Bug
- **Where**: [RoomService.java](../src/main/java/com/staffapp/housekeeping/room/RoomService.java#L33)
- **Status**: fixed (enforce-tenant-claim)

An unknown id throws a bare `RuntimeException`, so the API answers **500**. There is no `@ControllerAdvice` or
`ProblemDetail` error handling. Evidence: `/api/rooms/999` → 500.

**Possible action**: add a `NotFoundException` and a `@RestControllerAdvice` that maps errors to `ProblemDetail`
responses (400, 403, 404, 409).

## 2026-12-24 — 🟠 Hard-coded secrets, no issuer or audience check

- **Category**: Security
- **Where**: [application.yml](../src/main/resources/application.yml#L17),
  [TestJwtFactory.java](../src/test/java/com/staffapp/housekeeping/TestJwtFactory.java#L23),
  [SecurityConfiguration.java](../src/main/java/com/staffapp/housekeeping/security/SecurityConfiguration.java#L45)
- **Status**: open

The JWT signing secret and the DB credentials (line 7) are hard-coded in `application.yml`, and the secret is copied in
`TestJwtFactory`. The decoder checks only the signature and expiry, not the issuer or audience.

**Possible action**: read the secrets from environment variables and keep the defaults only in a dev/test profile.
Add issuer and audience validators to the `JwtDecoder`.

## 2026-12-24 — 🟠 Compose enables the dev profile and the token endpoint

- **Category**: Security
- **Where**: [docker-compose.yml](../docker-compose.yml#L20),
  [DevTokenController.java](../src/main/java/com/staffapp/housekeeping/dev/DevTokenController.java#L43)
- **Status**: open

Compose turns on the `dev` profile by default, which serves the unauthenticated `/dev/tokens` endpoint. Anyone who
can reach the app can mint a MANAGER token. Evidence: `/dev/tokens` returned all 5 users.

**Possible action**: do not activate `dev` in the default compose service (use an opt-in override). Bind the endpoint
to localhost only, or document the risk.

## 2026-12-24 — 🟡 PMS client has no profile and no commit guarantee

- **Category**: Tech debt
- **Where**: [LoggingPmsClient.java](../src/main/java/com/staffapp/housekeeping/pms/LoggingPmsClient.java#L11)
- **Status**: open

`LoggingPmsClient` is a plain `@Component` with no profile, so it would silently "notify" in production. For the
hand-over feature, the PMS call has to be consistent with the DB commit.

**Possible action**: restrict it to `dev`/`test` profiles. Notify from a
`@TransactionalEventListener(phase = AFTER_COMMIT)`, or use an outbox if delivery must be guaranteed.

## 2026-12-24 — 🟡 Tenant errors are plain text, missing tenant gives 500

- **Category**: Bug
- **Where**: [TenantFilter.java](../src/main/java/com/staffapp/housekeeping/tenant/TenantFilter.java#L31),
  [CurrentEstablishment.java](../src/main/java/com/staffapp/housekeeping/tenant/CurrentEstablishment.java#L16)
- **Status**: partly fixed (enforce-tenant-claim: ProblemDetail body; missing tenant 500 still open)

`TenantFilter` writes its errors as plain text instead of a consistent error body. `CurrentEstablishment.getId()`
throws `IllegalStateException` (→ 500) when no tenant is set. The `ThreadLocal` (line 8) does not reach async work.

**Possible action**: return a `ProblemDetail` JSON body from the filter, and map a missing tenant to a 4xx. Document
that tenant context must be passed explicitly to async tasks.

## 2026-12-24 — 🟡 No tests for tenant or role rules

- **Category**: Test
- **Where**: [RoomControllerTest.java](../src/test/java/com/staffapp/housekeeping/room/RoomControllerTest.java#L23)
- **Status**: partly fixed (enforce-tenant-claim: tenant tests added; role tests still open)

The tests cover only the happy path and the "no token" case. Nothing checks tenant isolation (header ≠ claim, another
establishment's id) or role rules, which is how the two critical issues above went unnoticed.

**Possible action**: add rejection tests for each forbidden case: header mismatch, another establishment's room,
unknown id, wrong role.

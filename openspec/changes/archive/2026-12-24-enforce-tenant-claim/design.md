# Design

## Context

`TenantFilter` is a servlet `@Component` (`OncePerRequestFilter`, lowest precedence), so it runs after Spring
Security's filter chain: the `JwtAuthenticationToken` is already in the `SecurityContextHolder` when it executes, and
unauthenticated calls are already rejected with 401. It only validates that the header is numeric and writes a plain
text 400. `RoomService.findById` uses `JpaRepository.findById` and throws `RuntimeException` (500).

## Goals / Non-Goals

**Goals:**
- One single place where the header is checked against the token, so no feature can forget it.
- A reusable "not found in this establishment" path answering 404 with `ProblemDetail`.

**Non-Goals:**
- Choosing the establishment from the token alone (dropping the header): the front end contract keeps the header.
- Multi-establishment users: a token carries exactly one `establishment_id`.

## Decisions

1. **Check the claim inside `TenantFilter`.** After the numeric check, read the `Jwt` from the
   `SecurityContextHolder` and compare its `establishment_id` claim (read as a number, accepting string or numeric
   JSON) with the header; on mismatch, write a 403 `ProblemDetail` and stop the chain.
   - Alternative: a Spring Security `AuthorizationManager` on `/api/**`. Cleaner wiring, but splits tenant logic in two
     places. Alternative: derive the establishment from the token and ignore the header: simpler, but silently
     diverges from the front-end contract.
   - If no `JwtAuthenticationToken` is present (should not happen after the security chain), answer 403: fail closed.
2. **Filter errors as `ProblemDetail` JSON.** The filter cannot use `@RestControllerAdvice`, so it serialises a
   `ProblemDetail` with the application's injected JSON mapper (Jackson 3 `JsonMapper` on Spring Boot 4) and `application/problem+json`.
3. **`ResourceNotFoundException` + `@RestControllerAdvice` in a new `web` package.** A small
   `web.ResourceNotFoundException` mapped to 404 by a global `web.ApiExceptionHandler`, which also maps
   `MethodArgumentNotValidException` to 400. Later features reuse it. Deliberately minimal: a fuller error system
   (error codes, catalogue, consistent field errors) is a later change and a to-do in NOTES.md.
4. **Scoped repository lookups.** `RoomRepository.findByIdAndEstablishmentId(id, establishmentId)`; the service
   takes the establishment id explicitly, like `findByEstablishment` already does.

## Risks / Trade-offs

- [Filter order changes silently and `TenantFilter` runs before authentication] -> the fail-closed branch answers 403,
  and a test with a valid token on the wrong establishment guards the behaviour.
- [Claim type differs between issuers (string vs number)] -> parse both, reject anything else with 403.

## Migration Plan

No data migration. Clients already sending their own establishment are unaffected; a client relying on the cross-tenant
behaviour breaks on purpose (documented in NOTES.md).

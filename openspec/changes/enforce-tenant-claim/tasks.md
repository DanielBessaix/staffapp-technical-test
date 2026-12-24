# Tasks

## 1. Header verified against the token

- [x] 1.1 Write failing tests in a new `tenant/TenantFilterTest` (MockMvc on `/api/rooms`): alice with header 2 -> 403, marc with header 2 -> 403, missing header -> 400 problem detail, `abc` header -> 400, no token -> 401; verify they fail for the 403 cases
- [x] 1.2 Make `TenantFilter` compare the header with the `establishment_id` claim of the authenticated JWT (fail closed when absent) and write 400/403 as `application/problem+json`; verify `./mvnw -B test -Dtest=TenantFilterTest` passes

## 2. Rooms scoped by establishment

- [x] 2.1 Add failing tests to `RoomControllerTest`: `GET /api/rooms/11` as alice -> 404, `GET /api/rooms/999999` -> 404 with problem detail; verify they fail
- [x] 2.2 Create the `web` package with `ResourceNotFoundException` and a global `ApiExceptionHandler` (`@RestControllerAdvice`) mapping it to a 404 `ProblemDetail` (and bean validation errors to 400); keep it minimal
- [x] 2.3 Add `RoomRepository.findByIdAndEstablishmentId`, make `RoomService.findById` take the establishment id and throw `ResourceNotFoundException`, pass `CurrentEstablishment.getId()` from `RoomController`; verify `./mvnw -B test -Dtest=RoomControllerTest` passes

## 3. Wrap-up

- [x] 3.1 Update `NOTES.md` (technical choices: header checked against the claim, 403 on mismatch, 404 across tenants; to do: remaining inherited issues, a fuller error system) and verify the file stays under one page
- [x] 3.2 Run `./mvnw -B clean test` and verify the whole suite passes (report explicitly if Docker is unavailable)

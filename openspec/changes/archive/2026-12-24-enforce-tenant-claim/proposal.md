# Proposal

## Why

The establishment a request acts on comes from the `X-ESTABLISHMENT-ID` header, but nothing checks it against the
`establishment_id` claim of the caller's token. Any authenticated user can read, and soon write, another campsite's
data by changing one header. `GET /api/rooms/{id}` also returns rooms of other establishments and answers 500 for an
unknown id. Every upcoming cleaning-task story relies on the current establishment, so this must be fixed first.

## What Changes

- **BREAKING** A request to `/api/**` whose `X-ESTABLISHMENT-ID` header differs from the token's `establishment_id`
  claim is rejected with `403 Forbidden` (previously accepted).
- A missing or malformed header keeps answering `400 Bad Request`, now with a `ProblemDetail` body.
- `GET /api/rooms/{id}` only returns a room of the current establishment; a room of another establishment or an
  unknown id answers `404 Not Found` with a `ProblemDetail` body instead of `200` / `500`.
- A shared error-handling base maps "not found in the current establishment" to 404 for every feature.

## Capabilities

### New Capabilities

- `tenant-isolation`: how the current establishment of a request is resolved and verified against the caller's token,
  and how resources of other establishments are hidden.
- `rooms`: reading the accommodations of the current establishment (list and by id).

### Modified Capabilities

None (no existing specs).

## Impact

- Code: `tenant/TenantFilter`, `room/RoomService`, `room/RoomController`, a new global exception handler.
- API: `/api/**` with a header that does not match the token now answers 403; `/api/rooms/{id}` answers 404 across
  establishments.
- Tests: new rejection tests in `RoomControllerTest` and a tenant filter test; existing tests keep passing because they
  already send the caller's own establishment.
- No schema change.

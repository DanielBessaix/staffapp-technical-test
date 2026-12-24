# tenant-isolation Specification

## Purpose

Guarantees that every API request acts on exactly one establishment, the one of the authenticated user, and that data
of other establishments is never visible.

## Requirements

### Requirement: Current establishment header is mandatory
Every `/api/**` request SHALL carry an `X-ESTABLISHMENT-ID` header holding a numeric establishment id. A request
without it, or with a non-numeric value, MUST be rejected with `400 Bad Request` and a problem-detail body. Applies to
both STAFF and MANAGER.

#### Scenario: Missing header
- **WHEN** alice calls `GET /api/rooms` with a valid token and no `X-ESTABLISHMENT-ID` header
- **THEN** the API answers `400 Bad Request` with a problem-detail body

#### Scenario: Malformed header
- **WHEN** alice calls `GET /api/rooms` with `X-ESTABLISHMENT-ID: abc`
- **THEN** the API answers `400 Bad Request` with a problem-detail body

### Requirement: Header must match the token establishment
The `X-ESTABLISHMENT-ID` header SHALL equal the `establishment_id` claim of the caller's token. A mismatch MUST be
rejected with `403 Forbidden` and a problem-detail body before any data is read or written, whatever the role.

#### Scenario: Staff targets another establishment
- **WHEN** alice (STAFF, establishment 1) calls `GET /api/rooms` with `X-ESTABLISHMENT-ID: 2`
- **THEN** the API answers `403 Forbidden`

#### Scenario: Manager targets another establishment
- **WHEN** marc (MANAGER, establishment 1) calls `GET /api/rooms` with `X-ESTABLISHMENT-ID: 2`
- **THEN** the API answers `403 Forbidden`

#### Scenario: Matching header
- **WHEN** nina (MANAGER, establishment 2) calls `GET /api/rooms` with `X-ESTABLISHMENT-ID: 2`
- **THEN** the API answers `200 OK` with the rooms of establishment 2 only

### Requirement: Unauthenticated requests are rejected first
A `/api/**` request without a valid token SHALL be rejected with `401 Unauthorized`, regardless of the header.

#### Scenario: No token
- **WHEN** a client calls `GET /api/rooms` with `X-ESTABLISHMENT-ID: 1` and no token
- **THEN** the API answers `401 Unauthorized`

### Requirement: Resources of other establishments are not found
A tenant-owned resource (room, staff, cleaning task) looked up by id that does not belong to the current establishment
SHALL answer `404 Not Found`, exactly like an unknown id, so its existence is never disclosed.

#### Scenario: Unknown and foreign ids look the same
- **WHEN** alice (establishment 1) requests a resource of establishment 2 by id, then an id that does not exist
- **THEN** both answers are `404 Not Found` with the same problem-detail shape

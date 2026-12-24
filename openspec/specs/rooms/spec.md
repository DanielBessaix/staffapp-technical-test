# rooms Specification

## Purpose

Lets staff and managers read the accommodations (mobile homes, chalets, tents) of their own campsite.

## Requirements

### Requirement: List the rooms of the current establishment
`GET /api/rooms` SHALL return `200 OK` with the rooms of the current establishment only, ordered by number. Allowed for
STAFF and MANAGER.

#### Scenario: Staff lists their rooms
- **WHEN** alice (STAFF, establishment 1) calls `GET /api/rooms` with `X-ESTABLISHMENT-ID: 1`
- **THEN** the API answers `200 OK` with the 10 rooms A01 to A10, and none of establishment 2

### Requirement: Get a room of the current establishment by id
`GET /api/rooms/{id}` SHALL return `200 OK` with the room when it belongs to the current establishment. A room of
another establishment or an unknown id MUST answer `404 Not Found` with a problem-detail body, never `500`. Allowed for
STAFF and MANAGER.

#### Scenario: Room of the current establishment
- **WHEN** alice (establishment 1) calls `GET /api/rooms/1`
- **THEN** the API answers `200 OK` with room A01

#### Scenario: Room of another establishment
- **WHEN** alice (establishment 1) calls `GET /api/rooms/11` (room B01 of establishment 2)
- **THEN** the API answers `404 Not Found` with a problem-detail body

#### Scenario: Unknown room
- **WHEN** alice calls `GET /api/rooms/999999`
- **THEN** the API answers `404 Not Found` with a problem-detail body

---
description: Review the code for authentication, authorization and multi-tenant isolation flaws
agent: agent
tools: ['search', 'usages', 'problems']
---

Review ${input:scope:the whole code base} for security issues, without modifying files.

Check in particular, against [the repository instructions](../copilot-instructions.md):

- `X-ESTABLISHMENT-ID` is compared with the token's `establishment_id` claim before being trusted.
- Every repository query and lookup by id on tenant-owned data is scoped by `CurrentEstablishment.getId()`.
- Entities referenced in requests (room, assignee…) belong to the current establishment.
- Manager-only actions are protected by `@PreAuthorize("hasRole('MANAGER')")` and tested with a STAFF token.
- Error responses do not leak existence of other establishments' data (404 rather than 403), stack traces or SQL.
- Input validation on every request body and path/query parameter.
- `dev` profile endpoints (`/dev/**`, Swagger) cannot be enabled in production; no real secrets committed.
- PMS notifications only after commit, never for rolled-back changes.

Report each finding as: severity, file and line, exploit scenario, suggested fix, and the test that would prove it.

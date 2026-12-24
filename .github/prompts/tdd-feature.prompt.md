---
description: Implement a user story test-first, respecting the business, security and multi-tenancy rules
agent: agent
---

Implement the following user story or rule test-first: ${input:story:Which user story or rule?}

Follow [the repository instructions](../copilot-instructions.md) and the brief in
[candidate-brief.md](../../candidate-brief.md).

1. Restate the rule and list the open points; pick a reasonable decision for each and add it to the
   **Assumptions** section of `NOTES.md`.
2. List the test cases before writing code: happy path, then every rejection (wrong role, other establishment,
   invalid input, invalid state transition, conflicting task). Show the list and wait for confirmation.
3. For each case: write the failing test (`@SpringBootTest` + MockMvc + `TestJwtFactory` + `DemoData`), run it with
   `./mvnw -B test -Dtest=<Class>`, then write the minimal code to make it pass.
4. Add a Flyway migration `V{n}__*.sql` if the schema changes; never edit an existing one.
5. Run the full suite `./mvnw -B clean test`.
6. Update the **API** and **Technical choices** sections of `NOTES.md`, and propose a commit message.

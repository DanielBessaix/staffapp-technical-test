# AGENTS.md

Guidance for AI coding agents working on this repository.

The full, authoritative instructions live in [`.github/copilot-instructions.md`](.github/copilot-instructions.md):
read them before changing anything. Key points:

- Read [`candidate-brief.md`](candidate-brief.md) (the need) and [`README.md`](README.md) (setup) first.
- Keep it simple (KISS): code must be readable by a human first. Choose the most straightforward solution that meets
  the rules, with explicit names and short methods. Avoid clever tricks, speculative abstractions and extra layers or
  patterns that no current need justifies.
- Build and test with the wrapper: `./mvnw -B clean test` (Docker required for Testcontainers).
- Multi-tenancy and role checks are non-negotiable: scope every query by `CurrentEstablishment.getId()`, check it
  against the token's `establishment_id`, and restrict planning to `ROLE_MANAGER`.
- Schema changes only through new Flyway migrations; never edit an existing one.
- Every business and security rule needs a test, including the rejected cases.
- Never create or edit `NOTES.md`: the developer writes it by hand. Keep your notes (assumptions, API, technical
  choices, AI usage, to-dos) in `notes.md` in your session folder, outside the repository, never committed.

Reusable prompts are in [`.github/prompts`](.github/prompts), a review agent in
[`.github/agents`](.github/agents) and skills in [`.github/skills`](.github/skills). Use the `finding` skill
(`/finding`) to log anything to handle later in [`notes/finding.md`](notes/finding.md).

Features are specified with [OpenSpec](https://github.com/Fission-AI/OpenSpec) before being coded: specs live in
[`openspec/specs`](openspec/specs), changes in [`openspec/changes`](openspec/changes), the project context in
[`openspec/config.yaml`](openspec/config.yaml) and the workflow skills in [`.agents/skills`](.agents/skills). Start a
change with `/openspec-propose "<idea>"`, implement it with `/openspec-apply-change`, then archive it.

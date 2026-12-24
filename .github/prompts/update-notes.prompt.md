---
description: Draft notes for NOTES.md from the current branch changes, in the session folder
agent: agent
tools: ['search', 'changes', 'editFiles']
---

`NOTES.md` at the repository root is written by the developer only: never create or edit it.

Create or update `notes.md` in your session folder (outside the repository, never committed) from the changes on the
current branch (compare with `main`), as material the developer can use to write `NOTES.md`.

It must fit on one page and contain exactly these five sections, as required by
[candidate-brief.md](../../candidate-brief.md):

1. **Assumptions** — the open points of the need and the decision taken for each.
2. **API** — the endpoints, one line each: method, URL, role, main status codes.
3. **Technical choices** — the important decisions and why, including changes to the inherited code.
4. **AI usage** — tools used, what was delegated, what was corrected or rejected.
5. **To do** — unfinished work, issues seen in the existing code but left aside, improvements with more time.

Keep existing content that is still accurate; be concise and factual, no marketing tone.

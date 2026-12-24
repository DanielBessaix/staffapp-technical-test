---
name: finding
description: Record something found for later (bug, security gap, smell, idea, open question) by appending an entry to notes/finding.md. Use when the user invokes /finding or asks to note, log or keep a finding for later.
argument-hint: What did you find? (optionally with a file or line)
user-invokable: true
---

# Finding

Append the user's finding to [`notes/finding.md`](../../../notes/finding.md) so it can be handled later. Only record
it: do not fix the code, do not change any other file.

## Steps

1. Take the finding from the user's message. If it is empty, ask what to record and stop.
2. If the finding mentions code, locate it (search, view) to get the exact file path and line. Do not guess.
3. Create `notes/finding.md` with the header below if it does not exist.
4. If an open entry already describes the same problem, add the new detail to that entry instead of duplicating it.
5. Otherwise append a new entry at the **end** of the file, using the template below. Never rewrite or delete existing
   entries.
6. Reply with one line: the title of the entry and its category.

## File header

```markdown
# Findings

Things noticed while working, to handle later. Newest at the bottom.
```

## Entry template

```markdown
## YYYY-MM-DD — <short title>

- **Category**: Bug | Security | Business rule | Tech debt | Test | Idea | Question
- **Where**: [path/File.java](../path/File.java#L42) (or "n/a")
- **Status**: open

<What was found and why it matters, in 1–3 sentences.>

**Possible action**: <the suggested fix or next step, or "to investigate">
```

## Rules

- Use today's date (`YYYY-MM-DD`) and a title of at most ten words.
- Pick the category that matches best; use **Security** for anything touching authentication, roles or tenant
  isolation.
- Links in the file are relative to `notes/` (prefix repository paths with `../`).
- Keep the user's meaning; fix wording only for clarity. Write in English.
- Never put secrets, tokens or personal data in the file.
- When a finding is fixed, set its **Status** to `done` instead of deleting it.

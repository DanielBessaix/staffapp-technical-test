# OpenSpec workflows

How a feature goes from idea to archived spec in this repository. Schema: `spec-driven`
([config.yaml](../openspec/config.yaml)); workflow skills in [.agents/skills](../.agents/skills).

| Skill / command            | Role                                                                 |
|----------------------------|----------------------------------------------------------------------|
| `/openspec-explore`        | Think the problem through; no artifact unless the user asks          |
| `/openspec-propose`        | Create the change and all its artifacts in one go                    |
| `/openspec-update-change`  | Revise the artifacts of a change and keep them coherent; never code  |
| `/openspec-apply-change`   | Implement `tasks.md`, ticking `- [x]` one task at a time             |
| `/openspec-sync-specs`     | Merge the delta specs into `openspec/specs` without archiving        |
| `/openspec-archive-change` | Check, sync if needed, move the change to `changes/archive`          |

## 1. Change lifecycle

```mermaid
stateDiagram-v2
    direction LR
    [*] --> Exploring : /openspec-explore (optional)
    Exploring --> Proposed : /openspec-propose
    [*] --> Proposed : /openspec-propose
    Proposed --> Proposed : /openspec-update-change
    Proposed --> InProgress : /openspec-apply-change
    InProgress --> Proposed : design issue found, update artifacts
    InProgress --> InProgress : next task, tick checkbox
    InProgress --> Implemented : all tasks done, mvnw clean test green, NOTES.md updated
    Implemented --> Synced : /openspec-sync-specs (optional)
    Implemented --> Archived : /openspec-archive-change
    Synced --> Archived : /openspec-archive-change
    Archived --> [*]
```

## 2. Artifacts of a change (`spec-driven`)

```mermaid
flowchart LR
    subgraph change["openspec/changes/change-name"]
        meta[".openspec.yaml<br/>schema, flags"]
        proposal["proposal.md<br/>why, what, out of scope"]
        specs["specs/capability/spec.md<br/>delta: ADDED, MODIFIED,<br/>REMOVED, RENAMED requirements"]
        design["design.md<br/>technical decisions (optional)"]
        tasks["tasks.md<br/>test-first checklist"]
    end

    proposal --> specs
    proposal --> design
    specs --> tasks
    design --> tasks
    tasks --> apply(["/openspec-apply-change"])

    config["openspec/config.yaml<br/>context and rules"] -. constrains .-> proposal
    config -. constrains .-> specs
    config -. constrains .-> tasks
```

Project rules from [config.yaml](../openspec/config.yaml): every spec states tenant isolation (other establishments
answer 404), allowed roles, HTTP status codes and rejected cases as scenarios; tasks are test-first, add a new Flyway
migration for any schema change, and end with `./mvnw -B clean test` plus a `NOTES.md` update.

## 3. Apply loop

```mermaid
flowchart TD
    start(["/openspec-apply-change"]) --> select["Select the change"]
    select --> instr["openspec instructions apply --json"]
    instr --> state{"State?"}
    state -- blocked --> missing["Report missing artifacts<br/>and recovery step"] --> stop(["Pause"])
    state -- all_done --> done(["Suggest review, then archive"])
    state -- ready --> read["Read proposal, specs, design, tasks"]
    read --> next["Pick next pending task"]
    next --> test["Write failing test"]
    test --> code["Implement minimal change"]
    code --> tick["Tick the task: - [ ] to - [x]"]
    tick --> rerun["Rerun apply instructions<br/>to confirm progress"]
    rerun --> more{"Tasks left?"}
    more -- yes --> issue{"Unclear task, design issue,<br/>extra scope or blocker?"}
    issue -- no --> next
    issue -- yes --> ask(["Pause and ask,<br/>maybe /openspec-update-change"])
    more -- no --> verify["./mvnw -B clean test<br/>update NOTES.md"]
    verify --> done
```

## 4. Archive and spec sync

```mermaid
flowchart TD
    start(["/openspec-archive-change"]) --> art{"All artifacts<br/>done or skipped?"}
    art -- no --> c1{"User confirms?"}
    c1 -- no --> cancel(["Cancel"])
    c1 -- yes --> tsk
    art -- yes --> tsk{"All tasks ticked?"}
    tsk -- no --> c2{"User confirms?"}
    c2 -- no --> cancel
    c2 -- yes --> target
    tsk -- yes --> target{"archive/YYYY-MM-DD-name<br/>already exists?"}
    target -- yes --> collision(["Stop: rename the change<br/>or the existing archive"])
    target -- no --> delta{"Delta specs<br/>to sync?"}
    delta -- no --> move
    delta -- yes --> choice{"Sync now, archive<br/>without syncing, cancel?"}
    choice -- cancel --> cancel
    choice -- archive without syncing --> move
    choice -- sync now --> sync["openspec-sync-specs:<br/>merge delta into<br/>openspec/specs/capability/spec.md"]
    sync --> check{"Main specs match<br/>the delta?"}
    check -- no --> mismatch(["Stop: nothing moved,<br/>fix and rerun"])
    check -- yes --> move["Move change to<br/>openspec/changes/archive/YYYY-MM-DD-name"]
    move --> summary(["Display summary"])
```

Sync rules: ADDED requirements are appended, MODIFIED replace the existing requirement, REMOVED are deleted, RENAMED
change the heading. A new capability can only be created from ADDED requirements.

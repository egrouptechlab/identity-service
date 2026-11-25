# Module brief 09: `pipeline` (pipeline configuration and the stage read services)

**Package ownership.** `platform.pipeline`.

Plan: *Modules → 9. `pipeline`* (tier 2, foundation). Contracts: portal *Pipelines —
`/admin/pipelines`*; mobile *Reference data* (`pillars[].stages`) and *Enrolments* (stage events,
`stageCode`, `skippedStageCodes`). Schema: `pipeline_definition`, `stage_definition`.

## Goal

Pillar configurators manage each pillar's pipeline and its stages from the portal, through
commands that keep the stages numbered 1 to n and never change a stage code the field app relies
on. The enrolment module (phase 3) gets the read services its stage engine needs.

## Prerequisites

- Phase 2 so far: `pillar` (`PillarService`), `PermissionEvaluator`, `@Auditable`, `LookupRules`,
  the envelope and lists.
- What exists: `PipelineDefinition` and `StageDefinition` entities, their repositories,
  `StageMapper`, and `PipelineService.listFieldPipelines()`, which `/references` uses.
- Seeded: version 1 pipelines for VAWG, WEE, SRHR and WROS (portal history) and version 2
  field pipelines for VAWG, WEE and SRHR. Leadership has none. Pipeline administration
  uses global HTTP CRUD method gates; pillar ids select domain configuration, not permission scope.

No schema change is needed.

## Routes

All routes use global HTTP CRUD gates: reads require `READ`, creates require `WRITE`, and updates
require `UPDATE`. The pillar path selects which pipeline is being read or changed; it does not
restrict access.

| Route | Body or query | Notes |
| --- | --- | --- |
| `GET /admin/pipelines` | list params, `include=stages` | Pipelines of the pillars the caller configures; stages by `step_no` |
| `GET /admin/pipelines/pillars` | — | Active pillars the caller can configure (the contract's `?catalog=pillars`) |
| `GET /admin/pipelines/:id` | — | One pipeline with its stages |
| `GET /admin/pipelines/:id/stages` | — | The pipeline's stages (the contract's `?table=stage_definition&pipeline_id=`) |
| `POST /admin/pipelines` | exactly `{ pillar_id, name, first_stage, last_stage }` | 201. Only for a pillar with no pipeline yet. Names 2–160 characters; first ≠ last |
| `PATCH /admin/pipelines/:id?operation=stage` | `{ action: "ADD", name, position }` | 201. Position 1 to n+1 |
|  | `{ action: "RENAME", stageId, name }` | Names unique in the pipeline, ignoring case |
|  | `{ action: "MOVE", stageId, direction }` | `UP` or `DOWN` |
|  | `{ action: "REMOVE", stageId }` | Soft delete; at least one stage stays |

Each command is atomic and renumbers the remaining stages 1 to n. A plain PATCH without
`operation=stage` → 422 "Use pipeline configuration commands". **Field pipelines** (version 2 and
up) take `add`, `rename` and `move`; `remove` → 422.

## Decided design

- **Classes.** `PipelineController` (thin). Services split by job: `PipelineQueryService` (list,
  get, the configurable pillars), `PipelineSetupService` (create) and `StageCommandService` (add,
  rename, move, remove). `PipelineService` stays the read service other modules call. One mapper
  per entity: `PipelineMapper`, and the existing `StageMapper`. Request bodies:
  `CreatePipelineDto` and `StageCommandDto` (one record; `action` decides which fields are needed).
- **Stage codes** are generated from the name when a stage is created (UPPER_SNAKE, unique within
  the pipeline, deleted stages included; `LookupRules.generateCode`) and never change. A rename
  changes only `name`, so no command can change a code the app stores.
- **Renumbering.** `(pipeline_id, step_no)` is unique and MySQL checks it row by row, so a command
  first moves the stages it renumbers to temporary negative numbers, flushes, then writes 1 to n.
  A removed stage keeps a negative `step_no` (minus its id), so it never takes a live number again.
- **New pipelines** get version 1, so they are portal pipelines; field pipelines start at version 2
  (`PipelineService.FIRST_FIELD_VERSION`).
- **Read services for `enrolment`** (`PipelineService`, returning DTOs):
  - `findActivePipeline(pillarId)`: the pillar's active pipeline with the highest version, with its
    active stages in order;
  - `findStageByCode(pipelineId, code)`;
  - `findNextStage(pipelineId, afterStepNo, skippedCodes)`: the next active stage not skipped, or
    none once the last stage is reached (mobile *Enrolments*, `SKIP`).
- **Audit.** Every changed row is audited by the entity listener: a command that renumbers four
  stages writes four rows, each carrying the command as its payload, so a stage's history is
  complete. `endpoint` is `/admin/pipelines/:id`.

## Done when

- Each route returns what the contract lists, with 403, 404 and 422 as above.
- Create makes the pipeline and its two stages (steps 1 and 2) and refuses a pillar that has one.
- Add, rename, move and remove leave the stages numbered 1 to n, refuse a duplicate name (ignoring
  case), a bad position, moving past either end, and removing the last stage.
- No command changes an existing stage's `code`.
- The read services return the highest active version, a stage by code, and the next stage that
  isn't skipped.
- `ModuleBoundariesTest` stays green.

## Decisions (2026-10-27, approved)

1. **Reads are sub-resources.** `GET /admin/pipelines/:id/stages` and `GET /admin/pipelines/pillars`
   replace the contract's `?table=stage_definition&pipeline_id=` and `?catalog=pillars`, so no route
   names a table (as decided for lookups). The stage commands keep the contract's
   `PATCH ?operation=stage` shape. The portal contract is updated, and the portal changes two calls.
2. **No removing a field pipeline's stage.** On a pipeline of version 2 or more (what the app
   shows), `remove` is refused with 422; `add`, `rename` and `move` are allowed. Until `enrolment`
   exists, `pipeline` can't tell whether a stage has events or enrolments at it. `enrolment` can
   relax this with a real in-use check, through an interface `pipeline` declares, when it is built.

## Raise these; don't decide them alone

- Creating a new version of a pipeline (how a field pipeline would lose a stage).
- Editing a stage's other columns (description, duration, `is_optional`, `leads_to_pillar_id`):
  the contract has no command for them.

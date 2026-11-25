# Module brief 13: `enrolment` (enrolments and the stage engine)

**Package ownership.** `platform.enrolment`; existing field controllers remain in this module.

Plan: *Modules → 13. `enrolment`* (tier 3, core flow). Contracts: mobile *Enrolments and stage events*;
portal *Field submissions — `/field-submissions`*, *Pillar programme records* (the `enrollment` register).
Schema: `enrollment`, `participant_stage_event` (and `vawg_enrollment_service_paths`, owned by `vawg`).

## Goal

A registered participant (or a WRO) is enrolled in a pillar and then moves through that pillar's field
pipeline. Enrolment is where a person's journey in one programme lives: their status, current stage,
answers, service paths and progress. Every stage move is an event the portal later reviews. This module
also implements `participants`' `ParticipantEnrolments`, so the service starts again.

## Prerequisites

- Built: `participants` (`ParticipantEnrolments` to implement; participants and organisations to enrol),
  `pipeline` (`PipelineService`: field pipelines and stages), `pillar`, `documents` (required-document status),
  `usermanagement` (`PermissionEvaluator`, `UserDirectoryService` for `recordedBy` names), the audit write path.
- Seeded: 20 enrolments, 19 stage events, 12 VAWG service paths; only the global CRUD codes are
  effective permissions.

## Routes

| Route | Permission | Notes |
| --- | --- | --- |
| `POST /field/participants/:id/enrolments` | `WRITE` | `Enrol`; 201 `Enrolment`, 200 on a `clientId` replay; 422 `ALREADY_ENROLLED` |
| `GET /field/participants/:id/enrolments/:pillar` | `READ` | `Enrolment` · 404 when missing |
| `GET /field/pillars/:pillar/enrolments` | `READ` | The caseload: `status`, `search`, paging, most recent activity first |
| `GET /field/participants/:id/enrolments/:pillar/stage-events` | `READ` | Newest first |
| `POST /field/participants/:id/enrolments/:pillar/stage-events` | `WRITE` | `SKIP`, `UNDO_SKIP`, `ADD_PATH`, `CLOSE_STAGE`; 201 with the updated `Enrolment` |
| Portal enrolment register | `READ` / `WRITE` / `UPDATE` by method | See decision 3 for the route |
| `GET /field-submissions`, `GET /field-submissions/:id` | `READ` | Stage events captured in the app; `reviewStatus` facet |
| `PATCH /field-submissions/:id` | `UPDATE` | `RECORDED` → `VERIFIED` or `DISPUTED` |

## Decided design

- **Enrolling** (`EnrolmentService`), in one transaction: the `enrollment` row (`entryCategory: "Intake"`, the
  pillar's first status, `currentStageId` = step 1 of the field pipeline, `answers`, `enrolledAt/By`,
  `lastActivityAt`), the step-1 `ADVANCE` event with `localRef` = `clientId`, the documents, and one audit row each.
  One enrolment per participant and pillar (unique key); a second → 422 `ALREADY_ENROLLED`.
- **The stage engine** (`StageEngine`): `advanceTo(enrolmentId, stageCode)` for record modules (moves only
  forward, passes over skipped stages, writes an `ADVANCE` event), and the four app events with the contract's
  rejections (`STAGE_NOT_SKIPPABLE`, `PATH_ALREADY_ACTIVE`, already skipped, reached or closed). Every event sets
  `lastActivityAt`. VAWG becomes `CLOSED` when `CASE_CLOSED` is reached; WEE becomes `APPROVED`
  when its grant application is approved.
- **Field reads:** the `Enrolment` model (`stageCode`, skipped and closed stages, `answers`, documents) and the
  caseload list. `servicePaths`, `graduation` and `progress` come from the pillar modules (decision 1).
- **Stored codes go upper-case**, per the standing rule: `stage_event_status` (`RECORDED`, `VERIFIED`,
  `DISPUTED`) and `source_channel` (`MOBILE`, `PORTAL`), as enums, with a migration for the seed.
- **Lombok DTOs, camelCase JSON**, short methods, mappers build the rows (as `participants`).
- **Implements `ParticipantEnrolments`**: live enrolments by participant, participants enrolled only outside a
  set of pillars, and participants enrolled in one pillar.

## Done when

- Enrolling writes the row, the step-1 event and the documents in one transaction; a second enrolment in the
  same pillar → 422 `ALREADY_ENROLLED`; a replayed `clientId` returns the same enrolment.
- Each app event type does what the contract's table says and is refused as it says; `advanceTo` never moves
  backwards and passes over skipped stages; VAWG closes on `CASE_CLOSED`.
- The caseload and enrolment reads use explicit domain filters, not authorization scopes. Global
  `READ` intentionally exposes every pillar's enrolments, including VAWG.
- Field submissions list, show and review events behind the global HTTP CRUD gates.
- `participants` uses enrolment metadata for domain display/filtering, not permission scoping.
- `ModuleBoundariesTest` stays green.

## Decisions (2026-10-28, approved)

1. **Pillar parts through a plug-in.** `enrolment` declares `PillarEnrollmentExtension`, keyed by pillar
   code; `vawg`, `wee` and `programmes` implement it when they are built. It is told of a new
   enrolment (VAWG writes the service paths from `answers.servicePaths`), adds a path (`ADD_PATH`), hears of
   a closed stage (VAWG closes the open paths on `SUPPORT_PLAN`), and supplies `servicePaths`, `graduation`
   and `progress`. Until then those come back empty and `ADD_PATH` is a 422. This replaces the plan's
   enrolment event.
2. **Shared typed intake (updated 2026-10-30).** Mobile and portal bind `answers` directly to a
   Lombok-backed `EnrollmentAnswersDto` with annotation validation. Optional `referralSource` applies
   to all pillars; optional `violenceTypes` and `servicePaths` are VAWG-only. Mobile requires an
   answer object, which may be empty; portal can omit it. Unknown fields and invalid codes/types
   return 422. The mapper explicitly builds the existing persisted JSON; no schema migration or
   generic form-parser layer is needed. Registration and enrolment remain shared platform logic.
3. **Portal routes** are `/pillars/:pillar/enrolments` (list, get, create, `PATCH entryCategory`), as
   `/pillars/:pillar/assignees`. Stage events are reviewed only through `/field-submissions`. Both
   replace `?table=`.
4. **Register and enrol in one portal call** through `ParticipantEnroller`, declared by `participants`
   and implemented by `enrolment`, in the registration's transaction (`enrolInPillarId`).

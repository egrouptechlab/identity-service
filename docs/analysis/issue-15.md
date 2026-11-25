# #15: Filter the VAWG survivor register by status and stage

**Status:** DRAFT
**Issue:** https://github.com/egrouptechlab/creaw-merl-backend-service/issues/15
**Branch:** `feature/14-17-enrolment-register`
**Type:** feature
**Pillars:** VAWG (implemented pillar-generically, like the rest of this route)

<!-- Implemented together with the enrolments slice of #14, and #16, #17 on this branch — all four
touch GET /pillars/:pillar/enrolments, its filters DTO, response DTO and mapper. This spec carries
the main design (filters DTO shape, facet, repository changes); #14/#16/#17's specs reference it
rather than repeating it. -->

## Summary

`GET /pillars/:pillar/enrolments` filters only by the record's `ACTIVE`/`INACTIVE` `status` and a
name/CREAW-ID/organisation-name `search`. This adds `enrollmentStatus` and `currentStageCode`
filters, plus a single-dimension `facet` for either one — reusing the generic `PaginatedResponseDto`
route's existing filter-resolution pattern (participant/organisation id sets), extended the same way
for the two new dimensions.

## Scope

**In:**
- `enrollmentStatus=OPEN|CLOSED|...` filter on `GET /pillars/:pillar/enrolments`.
- `currentStageCode=<code>` filter, resolved against the pillar's active pipeline.
- `facet=enrollmentStatus` or `facet=currentStageCode` (one at a time — see Open Questions for why
  not the issue's literal comma list), returning counts over the same filtered rows minus the
  faceted dimension itself.
- A new `PillarEnrollmentFiltersDto` (replacing the shared `FiltersDto` on this one route) and a new
  `PillarEnrollmentPageResponseDto` (replacing the shared `PaginatedResponseDto` on this one route,
  to carry `facets`), following the `ReferralFiltersDto`/`ReferralPageResponseDto` and
  `FieldSubmissionFiltersDto`/`FieldSubmissionPageResponseDto` precedent exactly.

**Out:**
- Changing what counts as a stage (`StageEngine` logic itself) — unchanged.
- Multi-dimension facets in one call (`facet=a,b`) — no precedent anywhere in the codebase; this
  spec implements one dimension per call, matching `referrals`' and `field-submissions`' existing
  `facet=` pattern.

**Backward compatibility:** additive. `GET /pillars/:pillar/enrolments` keeps its existing params and
response fields; `enrollmentStatus`, `currentStageCode`, `facet` are new optional query params, and
`facets` is a new optional response field (`null`/omitted unless `facet` is sent).

## Current Behaviour

- `PillarEnrollmentController.listEnrollments` (`platform/enrolment/controller/PillarEnrollmentController.java:37-40`)
  binds `shared.dto.FiltersDto` (`page`, `pageSize`, `search`, `status`) — no `enrollmentStatus` or
  stage filter, no `facet`.
- `PillarEnrollmentQueryService.listEnrollments` (`platform/enrolment/service/PillarEnrollmentQueryService.java:52-59`)
  resolves `search` into `participantIds`/`organisationIds` (via `ParticipantDirectoryService`) and
  calls `EnrollmentRepository.findRegister(pillarId, filters.getStatus(), anyone, participantIds,
  organisationIds, filters.toPageable())`.
- `EnrollmentRepository.findRegister` (`platform/enrolment/repository/EnrollmentRepository.java:91-99`)
  filters only `e.pillarId`, `e.deleted = false`, `e.status` (record status) and the
  participant/organisation id sets.
- A sibling query, `EnrollmentRepository.findCaseload` (same file, lines 82-89, used by the field
  app's caseload), **already** filters by `e.enrollmentStatus` — the pattern exists one query away,
  just not reused here.
- No facet exists on this route today. The closest precedents are `ReferralFiltersDto`/
  `ReferralQueryService` (`facet=status`, `platform/referrals/`) and `FieldSubmissionFiltersDto`/
  `FieldSubmissionQueryService` (`facet=stageEventStatus`, `platform/enrolment/`) — both single-
  dimension, both compute counts "over the same rows... without [that] filter."
- `PipelineService.findStageByCode(pipelineId, code)` (`platform/pipeline/service/PipelineService.java:58`)
  already resolves a stage code to a `StageResponseDto` within one pipeline — the lookup
  `currentStageCode` needs.

## Expected Behaviour

- Given `enrollmentStatus=OPEN` (or any other `EnrollmentStatus` value), when the register is
  listed, then only enrolments in that state return.
- Given `currentStageCode=<code>` naming a stage in the pillar's active pipeline, when listed, then
  only enrolments currently on that stage return. Given a code not in the pipeline, 422 naming the
  field.
- Given `facet=enrollmentStatus`, when listed, then the response includes `facets.enrollmentStatus`
  — every `EnrollmentStatus` value with its count (zero included), computed over the same
  pillar/search/status/currentStageCode/risk-level filters but ignoring any `enrollmentStatus` filter
  itself.
- Given `facet=currentStageCode`, when listed, then `facets.currentStageCode` gives each stage
  **code** (not id) in the pipeline with its count, computed the same way, ignoring
  `currentStageCode` itself.
- Given `facet` is anything else, 422 naming the field ("Use enrollmentStatus or currentStageCode.").
- Given none of these params, behaviour is byte-for-byte unchanged from today.

## Design

### Placement

No new module. `platform.enrolment` (tier 3) already owns this route, `EnrollmentRepository` and
`PillarEnrollmentQueryService`; the changes stay inside them. `PipelineService` (tier 2) is already a
dependency, reused for stage-code resolution.

### Routes and Payloads

`GET /pillars/:pillar/enrolments` — same path, same permission (`PARTICIPANT_READ`). New query
params:

| Param | Type | Rule |
|---|---|---|
| `enrollmentStatus` | `EnrollmentStatus` string | Unknown value → 422 (binding failure, existing enum-binding behaviour) |
| `currentStageCode` | string | Must name a stage in the pillar's active pipeline → 422 `currentStageCode` otherwise |
| `facet` | `enrollmentStatus` \| `currentStageCode` | Anything else → 422 `facet` |

Response `data` becomes `PillarEnrollmentPageResponseDto`: `items`, `page`, `pageSize`, `totalItems`,
`totalPages` (unchanged shape/values), plus `facets: { enrollmentStatus?: {...}, currentStageCode?:
{...} }` (`@JsonInclude(NON_NULL)`, omitted when `facet` isn't sent).

### Data and Schema

No schema change. `Enrollment.enrollmentStatus` and `Enrollment.currentStageId` already exist as
columns.

### Business Rules

| # | Rule (one testable sentence) | Service and method |
|---|---|---|
| R1 | `enrollmentStatus=X` returns only enrolments whose `enrollmentStatus` is `X`. | `PillarEnrollmentQueryService.listEnrollments` |
| R2 | `currentStageCode=X` resolves `X` against the pillar's active pipeline and returns only enrolments whose `currentStageId` matches; an unknown code is 422. | `PillarEnrollmentQueryService.listEnrollments` |
| R3 | `facet=enrollmentStatus` returns every `EnrollmentStatus` value with its count (zero included), ignoring any `enrollmentStatus` filter but respecting every other active filter. | `PillarEnrollmentQueryService.listEnrollments` / new `countByEnrollmentStatus` |
| R4 | `facet=currentStageCode` returns every pipeline stage's **code** with its count, ignoring any `currentStageCode` filter but respecting every other active filter. | same, / new `countByCurrentStage` |
| R5 | `facet` outside `{enrollmentStatus, currentStageCode}` is 422. | `PillarEnrollmentQueryService.listEnrollments` |

### Permissions

No change. `PARTICIPANT_READ` on the route's pillar already gates this (existing
`pillarFromPath(PARTICIPANT, "/pillars/{pillar}/enrolments/**", ...)` rule in
`RoutePermissionManager`). The new filters narrow rows within the caller's already-granted pillar —
no new cross-pillar exposure.

### Audit and Logging

No change. This is a read-only list route; no write, no `@Auditable`, no new log line (reads aren't
logged per convention).

### Classes to Add or Change

| Class | Change |
|---|---|
| `platform.enrolment.dto.PillarEnrollmentFiltersDto` | New, extends `shared.dto.FiltersDto`: adds `enrollmentStatus`, `currentStageCode`, `facet`. Replaces the plain `FiltersDto` binding on this route. |
| `platform.enrolment.dto.PillarEnrollmentPageResponseDto` | New: `items`, `page`, `pageSize`, `totalItems`, `totalPages`, `facets` (`Map<String, Map<String, Long>>`, `@JsonInclude(NON_NULL)`) — mirrors `ReferralPageResponseDto`. |
| `platform.enrolment.repository.EnrollmentRepository` | `findRegister` gains `enrollmentStatus`, `currentStageId` params (nullable, optional-filter style already used for `status`). New `countByEnrollmentStatus` and `countByCurrentStage` grouped-count queries, each accepting the same filter set minus the dimension being counted. |
| `platform.enrolment.service.PillarEnrollmentQueryService` | `listEnrollments` resolves `currentStageCode` via `PipelineService.findStageByCode` (422 if absent), passes the new params through, computes the requested facet, returns `PillarEnrollmentPageResponseDto`. |
| `platform.enrolment.controller.PillarEnrollmentController` | Binds `PillarEnrollmentFiltersDto` instead of `FiltersDto` on `listEnrollments`. |

## Safety and Privacy

`enrollmentStatus`/`currentStageCode` are already shown on every row today (not new exposure);
filtering by them doesn't reveal anything beyond what the caller's existing `PARTICIPANT_READ` grant
already shows. Facet counts are aggregate numbers within the caller's own pillar scope — no row-level
detail, no new exposure. None found beyond existing pillar scoping.

## Ripple

| Item | Affected? | What changes / why not |
|---|---|---|
| Portal | Yes | New filter/facet params on an existing route; portal can now build stage-tab counts without loading every row. |
| Field app | No | Doesn't call this portal route. |
| Channels service | No | Not a caller. |
| Reports and dashboards | No | Facet counts here are a portal UI convenience, not a donor/summary figure; no existing metric reads this route. |
| Portal contract | Yes | `docs/portal-api-contract.md` §Enrolments — new query params, the `facets` response field. |
| Mobile contract | No | Doesn't document this portal-only route. |
| Postman collection | Yes | Add `enrollmentStatus=`, `currentStageCode=`, `facet=enrollmentStatus`, `facet=currentStageCode` examples near "VAWG register". |
| `creaw.sql` + `docs/sql/` | No | No schema change. |
| Permissions and role matrix | No | No permission change. |
| `RoutePermissionManager` | No | No route or rule change. |
| `RedisKeys` | No | No Redis involvement. |
| `merl.*` settings / env vars | No | No new setting. |
| Plan / architecture docs | No | No module, owner or tier change. |

**Deploy order:** backend only. No schema script, no client release required first or after.

## Test Plan

### Service Tests

| Test (behaviour) | Covers |
|---|---|
| `enrollmentStatus=CLOSED` passes `EnrollmentStatus.CLOSED` into `findRegister` and only closed rows map through | R1 |
| `currentStageCode` resolves to the pipeline's stage id and is passed into `findRegister`; an unknown code is 422 on field `currentStageCode` | R2 |
| `facet=enrollmentStatus` calls the new count query and returns every status with its count, zero included | R3 |
| `facet=currentStageCode` calls the new count query and returns every pipeline stage's **code** (mapped from id via `PipelineService.findStages`), zero included for stages with no enrolments | R4 |
| `facet=something-else` is 422 on field `facet` | R5 |
| No new params set → `findRegister` called with the same arguments as before this change (regression) | R1-R4 (negative) |

### Authorization Tests

No change — no new or changed route, no new permission code.

### Postman

Add to the "VAWG register" area (folder 14 or 15, wherever the existing `GET
/pillars/vawg/enrolments?search={{runId}}` request lives): one request with `enrollmentStatus=OPEN`,
one with `currentStageCode=INTAKE`, one with `facet=enrollmentStatus` asserting the facet counts sum
to `totalItems` when no other filter narrows the set, one with an unknown `currentStageCode` asserting
422.

### Real-Database Checks

- The Mockito suite proves the service passes the right arguments; it can't prove the JPQL grouped-
  count queries actually run correctly against MySQL, or that `PipelineService.findStageByCode`
  resolves real seeded stage codes. `merl-verify` should run the new Postman requests against dev.

## Verification Signature

| # | Signal | Where | Expected |
|---|---|---|---|
| V1 | `enrollmentStatus=OPEN` narrows the register | Postman: new request | Only `OPEN` rows in `data.items` |
| V2 | `currentStageCode=INTAKE` narrows the register | Postman: new request | Only rows with that stage |
| V3 | `facet=enrollmentStatus` counts sum to `totalItems` with no other filter | Postman: new request | `sum(facets.enrollmentStatus.values()) == totalItems` |
| V4 | Unknown `currentStageCode` is refused | Postman: new request | 422, field `currentStageCode` |

## Open Questions

- **Confirmed with the user:** `facet` supports one dimension per call (`enrollmentStatus` *or*
  `currentStageCode`), not the issue's literal `facet=enrollmentStatus,currentStageCode` comma list
  — matching every other facet in the codebase, which is always single-dimension. If the portal
  genuinely needs both counts in one response later, that's a follow-up with its own design.
- Assumed: facet counts for `currentStageCode` key by the stage's **code**, not its numeric id,
  matching the filter's own param name and how `currentStage` already reads as a name (not id) on
  each row.

## Links

- Issue: https://github.com/egrouptechlab/creaw-merl-backend-service/issues/15
- Contract sections: `docs/portal-api-contract.md` §Enrolments (lines ~610-633)
- Related issues / PRs: #14 (enrolments slice), #16, #17 — same branch, same files

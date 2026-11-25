# #16: Show latest risk level on the VAWG survivor register

**Status:** DRAFT
**Issue:** https://github.com/egrouptechlab/creaw-merl-backend-service/issues/16
**Branch:** `feature/14-17-enrolment-register`
**Type:** feature
**Pillars:** VAWG

<!-- Implemented together with #14 (enrolments slice), #15, #17 on this branch. See
docs/analysis/issue-15.md for the shared filters/response DTO design this issue extends. -->

## Summary

Each VAWG enrolment row gains `latestRiskLevel` and `latestRiskAssessedAt` (the risk level is a
VAWG-only concept, so these are added through the existing `PillarEnrollmentExtension.
findRegisterFields` extension point VAWG already uses for counselling/legal-case/mediation summary
fields), plus a `latestRiskLevel=HIGH,SEVERE`-style filter.

## Scope

**In:**
- `latestRiskLevel` and `latestRiskAssessedAt` on every VAWG register row (`null` if no assessment).
- `latestRiskLevel=HIGH,SEVERE` (comma-separated `RiskLevel` values) filter, narrowing the register
  to enrolments whose **latest** assessment matches one of the given levels.

**Out:**
- Changing how a risk assessment is recorded in the field app.
- Any 422 when `latestRiskLevel` is sent for a non-VAWG pillar — it quietly matches nothing instead
  (see Open Questions for why).

**Backward compatibility:** additive. Two new, always-present (possibly `null`) fields on VAWG rows
only (via the existing pillar-fields mechanism, so non-VAWG rows are unaffected); one new optional
query param.

## Current Behaviour

- `GET /field/participants/{id}/enrolments/vawg/records/risk-assessments` reads one survivor's
  assessments at a time (`pillars.vawg.controller.VawgFieldRecordController`); there's no list view
  across survivors.
- `VawgMetricsRepository.countHighRisk` (`pillars/vawg/repository/VawgMetricsRepository.java:49-61`)
  already computes, for a batch of enrolment ids, whether each one's **latest** assessment (newest
  `assessment_date`, then highest `id`) is `HIGH`/`SEVERE` — via raw SQL with a `NOT EXISTS`
  self-join. This is a count only; no per-row values come back.
- `RiskAssessment` (`pillars/vawg/model/RiskAssessment.java`) has `enrollmentId`, `assessmentDate`
  (a `LocalDate`, no time component), `riskLevel` (`RiskLevel` enum: `LOW`, `MEDIUM`, `HIGH`,
  `SEVERE`). `RiskAssessmentRepository` currently only has `findByClientId` and
  `findByEnrollmentIdAndDeletedFalse` (paged, one enrolment) — no batch "latest per enrolment"
  query.
- `PillarEnrollmentExtension.findRegisterFields(enrollmentIds)`
  (`platform/enrolment/service/PillarEnrollmentExtension.java:47-52`) is the existing, already-used
  extension point for pillar-specific register fields; `VawgEnrollmentExtension.findRegisterFields`
  (`pillars/vawg/service/VawgEnrollmentExtension.java`) already adds `counsellingCount`,
  `legalCaseNumber`, `mediationCount`, etc. this way.
- `PillarEnrollmentQueryService.listEnrollments` resolves `search` into participant/organisation id
  sets *before* calling `EnrollmentRepository.findRegister`, exactly the pattern needed to resolve
  `latestRiskLevel` into a matching-enrolment-id set *before* the same call — except that resolution
  must happen through the pillar extension (tier boundary — see Design).

## Expected Behaviour

- Given any VAWG enrolment, when the register is listed, then its row includes `latestRiskLevel`
  (the `RiskLevel` of its latest assessment, or `null`) and `latestRiskAssessedAt` (that assessment's
  `assessmentDate`, a date — not a timestamp, since `RiskAssessment` records no time — or `null`).
- Given `latestRiskLevel=HIGH,SEVERE`, when the register is listed, then only enrolments whose latest
  assessment is `HIGH` or `SEVERE` return.
- Given `latestRiskLevel` is sent on a non-VAWG pillar's register, the result is an empty page (the
  extension point's default returns no matching ids) — not a 422.

## Design

### Placement

- Display fields: `pillars.vawg.service.VawgEnrollmentExtension.findRegisterFields` (tier 4), the
  existing extension point — no new class.
- Filter resolution: a new `PillarEnrollmentExtension.findEnrollmentIdsWithRiskLevel` **interface**
  method (declared in tier 3, `platform.enrolment`), implemented by `VawgEnrollmentExtension` (tier
  4). This mirrors `findRegisterFields` exactly, and is necessary because `EnrollmentRepository`
  (tier 3) can't query `vawg_risk_assessments` (owned by `pillars.vawg`, tier 4) directly — "lower
  needs an answer from higher: the lower module declares an interface, the higher implements it"
  (confirmed with the user as the right approach).
- A new `RiskAssessmentRepository` query for both purposes (latest-per-enrolment values, and
  matching-ids-by-level), reusing `countHighRisk`'s "newest date, then highest id" tie-break logic
  but in JPQL this time (so it returns rows/ids, not just a count).

### Routes and Payloads

`GET /pillars/:pillar/enrolments` — same path, same permission. New query param:

| Param | Type | Rule |
|---|---|---|
| `latestRiskLevel` | comma-separated `RiskLevel` | Unknown value → 422 (standard enum-binding failure); for a non-VAWG pillar, matches nothing (no 422) |

New response fields on VAWG rows (via `pillarFields`, flattened into the row like
`counsellingCount` etc.): `latestRiskLevel` (`RiskLevel` or `null`), `latestRiskAssessedAt` (date
string `YYYY-MM-DD`, or `null`).

### Data and Schema

No schema change.

### Business Rules

| # | Rule (one testable sentence) | Service and method |
|---|---|---|
| R1 | Each VAWG row's `latestRiskLevel`/`latestRiskAssessedAt` reflect its newest-dated assessment (ties broken by highest id), or `null` with none. | `VawgEnrollmentExtension.findRegisterFields` |
| R2 | `latestRiskLevel=X,Y` narrows the register to enrolments whose latest assessment's level is `X` or `Y`. | `PillarEnrollmentQueryService.listEnrollments` via `findEnrollmentIdsWithRiskLevel` |
| R3 | `latestRiskLevel` on a pillar with no risk-assessment concept matches nothing (empty page), not a 422. | Default `PillarEnrollmentExtension.findEnrollmentIdsWithRiskLevel` |

### Permissions

No change. Risk level is already behind this route's `PARTICIPANT_READ` on the caller's pillar — no
new exposure beyond callers already permitted to see this register.

### Audit and Logging

No change — read-only; `RiskAssessment` itself is unaffected (no write here). No new log line (the
logging rule already forbids logging reads, and risk level is sensitive VAWG data that must never
appear in a log line regardless).

### Classes to Add or Change

| Class | Change |
|---|---|
| `pillars.vawg.repository.RiskAssessmentRepository` | New `findLatestByEnrollmentIdIn(Collection<Integer> enrollmentIds)` (JPQL, "newest date then highest id" per enrolment, mirrors `countHighRisk`'s tie-break) and `findEnrollmentIdsWithLatestRiskLevelIn(Collection<RiskLevel> levels)` (same latest-per-enrolment logic, filtered to the given levels, returning enrolment ids). |
| `platform.enrolment.service.PillarEnrollmentExtension` | New `default Set<Integer> findEnrollmentIdsWithRiskLevel(Set<String> levels) { return Set.of(); }`. |
| `pillars.vawg.service.VawgEnrollmentExtension` | Implements the new method via `RiskAssessmentRepository.findEnrollmentIdsWithLatestRiskLevelIn`. `findRegisterFields` adds `latestRiskLevel`/`latestRiskAssessedAt` using `findLatestByEnrollmentIdIn`. |
| `platform.enrolment.service.PillarEnrollmentQueryService` | `listEnrollments`, when `latestRiskLevel` is set, calls `extensions.forPillar(pillarId).findEnrollmentIdsWithRiskLevel(...)` and passes the result into `findRegister` as an additional id-set filter (same `anyX`/`idsX` pattern as participant/organisation ids). |
| `platform.enrolment.repository.EnrollmentRepository` | `findRegister` (and the two facet-count queries from #15) gain an `anyRisk`/`riskEnrollmentIds` pair. |

## Safety and Privacy

Risk level is sensitive VAWG data (a survivor's danger level). It's returned only to callers already
permitted to see this enrolment (same `PARTICIPANT_READ`-on-pillar scoping as every other field on
the row — no new exposure path). It must never appear in a log line (existing rule, unaffected by
this change since nothing here logs). No masking needed — this isn't a contact or ID-number field.

## Ripple

| Item | Affected? | What changes / why not |
|---|---|---|
| Portal | Yes | Can triage the register by risk without opening each survivor individually. |
| Field app | No | Doesn't call this route; its own risk-assessment capture is unchanged. |
| Channels service | No | Not a caller. |
| Reports and dashboards | No | Reuses `countHighRisk`'s existing query logic but doesn't change what `HIGH_RISK_CASES` itself counts. |
| Portal contract | Yes | `docs/portal-api-contract.md` §Enrolments — new fields, new query param, noting they're VAWG-only. |
| Mobile contract | No | Doesn't document this portal route. |
| Postman collection | Yes | Add `latestRiskLevel=HIGH,SEVERE` example; assert the field appears (possibly `null`) on every VAWG row. |
| `creaw.sql` + `docs/sql/` | No | No schema change. |
| Permissions and role matrix | No | No permission change. |
| `RoutePermissionManager` | No | No route change. |
| `RedisKeys` | No | No Redis involvement. |
| `merl.*` settings / env vars | No | No new setting. |
| Plan / architecture docs | No | No module, owner or tier change. |

**Deploy order:** backend only.

## Test Plan

### Service Tests

| Test (behaviour) | Covers |
|---|---|
| An enrolment with two assessments shows the newer one's level/date on its register row | R1 |
| An enrolment with no assessment shows `null` for both fields | R1 |
| `latestRiskLevel=HIGH,SEVERE` resolves matching ids via the extension and passes them into `findRegister` | R2 |
| A non-VAWG pillar with `latestRiskLevel` set calls the default (empty) extension method and returns an empty page, not a 422 | R3 |
| Two assessments on the same date: the higher-id one wins (tie-break) | R1 |

### Authorization Tests

No change.

### Postman

Add `GET /pillars/vawg/enrolments?latestRiskLevel=HIGH,SEVERE` near "VAWG register"; assert every
item in `data.items` either has no `latestRiskLevel` sent or it's `HIGH`/`SEVERE`. Add a plain `GET
/pillars/vawg/enrolments` assertion that `latestRiskLevel`/`latestRiskAssessedAt` keys are present
(possibly `null`) on each row.

### Real-Database Checks

- The Mockito suite proves the service wiring; it can't prove the new JPQL's "latest per enrolment"
  tie-break matches `countHighRisk`'s existing raw-SQL version against real data, or that seeded risk
  assessments on dev produce the expected filtered set. `merl-verify` should run the new Postman
  requests and spot-check one known-`HIGH` survivor's row.

## Verification Signature

| # | Signal | Where | Expected |
|---|---|---|---|
| V1 | Every VAWG row has `latestRiskLevel`/`latestRiskAssessedAt` keys | Postman: "VAWG register" | Present, `null` or a real value |
| V2 | `latestRiskLevel=HIGH,SEVERE` narrows correctly | Postman: new request | Every row matches |

## Open Questions

- None outstanding on the design itself (the issue said none, and grounding confirmed the reusable
  query already exists).
- **Assumed** (flagged, not asked, since it's a natural consequence of the chosen design rather than
  a product decision): sending `latestRiskLevel` on a non-VAWG pillar's register returns an empty
  page rather than a 422, matching how other default `PillarEnrollmentExtension` methods behave
  (e.g. `findOpenServicePaths` defaults to an empty list for pillars without service paths, not an
  error).

## Links

- Issue: https://github.com/egrouptechlab/creaw-merl-backend-service/issues/16
- Contract sections: `docs/portal-api-contract.md` §Enrolments (lines ~610-633)
- Related issues / PRs: #14 (enrolments slice), #15, #17 — same branch, same files

# #14: Add search and sort to VAWG case and session list routes

**Status:** DRAFT
**Issue:** https://github.com/egrouptechlab/creaw-merl-backend-service/issues/14
**Branch:** `feature/14-17-enrolment-register`
**Type:** feature
**Pillars:** VAWG (implemented pillar-generically for the enrolments route, like the rest of it)

<!-- SCOPE NOTE (confirmed with the user): this issue asks for search/sort on 5 routes
(legal-cases, mediation-cases, counselling-sessions, court-sessions, mediation-sessions) plus sort
on enrolments. This spec covers only the enrolments slice, implemented together with #15/#16/#17 on
this branch since all four touch GET /pillars/:pillar/enrolments. The other 4 routes' search/sort
remain open work on #14 for a separate pass — do not close #14 on this PR alone. See
docs/analysis/issue-15.md for the fuller design this slice shares (filters DTO, response DTO). -->

## Summary

`GET /pillars/:pillar/enrolments` already supports `search`; it has no `sort`, so the portal loads
every row and sorts client-side. This adds `sort=field:asc|desc` for the register's date and status
columns, following the exact pattern `ProjectFiltersDto` already uses for `/projects`.

## Scope

**In:**
- `sort=field:asc|desc` on `GET /pillars/:pillar/enrolments`, for `enrolledAt`, `lastActivityAt`,
  `enrollmentStatus` (confirmed with the user — see Open Questions).
- Unknown sort field → 422 naming the field, with `id` always appended as a tiebreaker when not
  already present (matching `ProjectFiltersDto.toPageable()`'s existing behaviour).

**Out (this PR):**
- `search`/`sort` on `/pillars/vawg/legal-cases`, `/mediation-cases`, `/counselling-sessions`,
  `/court-sessions`, `/mediation-sessions` — remains open on #14 for a follow-up pass.
- Sorting by `participantName` (would need a join to participants/organisations) or by
  `currentStage` (ambiguous: alphabetical vs. pipeline order) — confirmed out with the user.
- CSV export (already out of scope per the issue itself; tracked separately).

**Backward compatibility:** additive. `sort` is a new optional query param; omitting it keeps
today's exact `id`-ascending order.

## Current Behaviour

- `PillarEnrollmentQueryService.listEnrollments` calls `filters.toPageable()`
  (`shared.dto.PagedFiltersDto.toPageable`, `shared/dto/PagedFiltersDto.java:66-68`), which always
  returns `PageRequest.of(page - 1, pageSize, Sort.by("id"))` — no sort param exists on this route at
  all.
- The exact pattern this issue asks for already exists elsewhere: `ProjectFiltersDto`
  (`platform/projects/dto/ProjectFiltersDto.java`) extends `FiltersDto`, adds a `sort` field
  defaulting to `"startDate:desc"`, and overrides `toPageable()` to parse `field:asc|desc` pairs
  (comma-separated for multiple), validate each field name against a `switch`-based allowlist (422
  `ValidationException.field("sort", UserMessages.NOT_AN_ALLOWED_VALUE)` otherwise), and always
  ensures `id` is included as a tiebreaker.

## Expected Behaviour

- Given `sort=enrolledAt:desc`, when the register is listed, then rows return newest-enrolled first,
  with `id` as an implicit tiebreaker.
- Given `sort=lastActivityAt:asc` or `sort=enrollmentStatus:asc`, behaviour follows the same pattern.
- Given `sort` on any other field, 422 naming the field.
- Given no `sort`, behaviour is unchanged (id ascending).

## Design

### Placement

No new module. The `sort` field and its validation live on `PillarEnrollmentFiltersDto` (new in
#15's spec — see `docs/analysis/issue-15.md`), which already replaces the plain `FiltersDto` binding
on this route for the status/stage filters. Adding `sort` there, rather than a separate class, avoids
a second new DTO for the same route.

### Routes and Payloads

`GET /pillars/:pillar/enrolments` — same path, same permission. New query param:

| Param | Type | Rule |
|---|---|---|
| `sort` | string | `field:asc\|desc`, comma-separated for multiple; `field` ∈ `{enrolledAt, lastActivityAt, enrollmentStatus, id}` — 422 `sort` otherwise |

No response shape change from this slice alone (facets/new fields are #15/#16/#17's own changes).

### Data and Schema

No schema change.

### Business Rules

| # | Rule (one testable sentence) | Service and method |
|---|---|---|
| R1 | `sort=enrolledAt:desc` (or any allowed field:direction) orders the register accordingly, with `id` as an implicit tiebreaker when not named. | `PillarEnrollmentFiltersDto.toPageable` |
| R2 | An unlisted sort field is 422 on field `sort`. | `PillarEnrollmentFiltersDto.toPageable` |
| R3 | No `sort` given orders by `id` only, unchanged from today. | `PillarEnrollmentFiltersDto.toPageable` |

### Permissions

No change.

### Audit and Logging

No change — read-only.

### Classes to Add or Change

| Class | Change |
|---|---|
| `platform.enrolment.dto.PillarEnrollmentFiltersDto` | (New per #15) Also adds `sort` and overrides `toPageable()`, mirroring `ProjectFiltersDto` exactly: parse, validate against `{enrolledAt, lastActivityAt, enrollmentStatus, id}`, append `id` if missing. |

## Safety and Privacy

None found — sorting doesn't change which rows are visible, only their order.

## Ripple

| Item | Affected? | What changes / why not |
|---|---|---|
| Portal | Yes | Can now request server-side sort instead of sorting the loaded page client-side. |
| Field app | No | Doesn't call this route. |
| Channels service | No | Not a caller. |
| Reports and dashboards | No | Ordering doesn't affect any aggregate figure. |
| Portal contract | Yes | `docs/portal-api-contract.md` §Enrolments — document `sort` and its allowed fields. |
| Mobile contract | No | Doesn't document this route. |
| Postman collection | Yes | Add a `sort=enrolledAt:desc` example and an unknown-field 422 example near "VAWG register". |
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
| `sort=enrolledAt:desc` produces a `Pageable` with that order plus `id` appended | R1 |
| `sort=lastActivityAt:asc,enrollmentStatus:desc` produces both orders, `id` appended | R1 |
| `sort=id:asc` doesn't duplicate the tiebreaker | R1 |
| `sort=participantName:asc` (or any other unlisted field) is 422 on field `sort` | R2 |
| No `sort` → `Sort.by("id")` only, unchanged | R3 |

These can be unit tests directly on `PillarEnrollmentFiltersDto.toPageable()` (a POJO method, no
mocks needed), mirroring however `ProjectFiltersDto` itself is tested, if a test exists for it — if
not, this is the first such test for this pattern in `platform.enrolment`.

### Authorization Tests

No change.

### Postman

Add `GET /pillars/vawg/enrolments?sort=enrolledAt:desc` and `?sort=notAField` (422) near the
existing "VAWG register" request.

### Real-Database Checks

- The Mockito/POJO suite proves the `Sort` object is built correctly; it can't prove MySQL actually
  orders by `enrolled_at`/`last_activity_at`/`enrollment_status` as expected (column name mapping,
  collation). `merl-verify` should run the new Postman requests against dev and eyeball the order.

## Verification Signature

| # | Signal | Where | Expected |
|---|---|---|---|
| V1 | `sort=enrolledAt:desc` returns newest-enrolled first | Postman: new request | Rows in descending `enrolledAt` |
| V2 | Unknown sort field is refused | Postman: new request | 422, field `sort` |

## Open Questions

- **Confirmed with the user:** sortable fields are `enrolledAt`, `lastActivityAt`,
  `enrollmentStatus` — not `participantName` (would need a join) or `currentStage` (ambiguous
  ordering).
- **Confirmed with the user:** this PR covers only the enrolments slice of #14. The other 4 routes
  (`legal-cases`, `mediation-cases`, `counselling-sessions`, `court-sessions`,
  `mediation-sessions`) are separate, remaining work — #14 stays open after this PR merges, to be
  picked up in a follow-up pass.

## Links

- Issue: https://github.com/egrouptechlab/creaw-merl-backend-service/issues/14
- Contract sections: `docs/portal-api-contract.md` §Enrolments (lines ~610-633)
- Related issues / PRs: #15 (same branch, shares `PillarEnrollmentFiltersDto`), #16, #17

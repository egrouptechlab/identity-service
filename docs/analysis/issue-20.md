# #20: Fix ignored search filter on field-submission list

**Status:** IMPLEMENTED — PR #29
**Issue:** https://github.com/egrouptechlab/creaw-merl-backend-service/issues/20
**Branch:** `fix/20-field-submission-search`
**Type:** bug
**Pillars:** VAWG (and, incidentally, every other pillar — `/field-submissions` is cross-pillar)

## Summary

`GET /field-submissions?search=...` silently ignores `search` and returns every submission, even
though the portal contract (line 693) already documents `search` as a supported parameter on this
route. This implements it, resolving the issue's own open question in favor of "implement," not
"reject with 422," since the contract already promises it.

## Scope

**In:**
- Reading `search` in `FieldSubmissionQueryService.listFieldSubmissions`, matching the participant or
  organisation name (and, as a side effect of reusing the existing lookup, the participant's CREAW ID)
  behind the enrolment the event belongs to.
- Making the `facet=stageEventStatus` counts respect the same `search` filter, so the counts match
  what the list actually shows.

**Out:**
- Any change to `pillarId`, `stageEventStatus` or `facet` filtering — unchanged.
- Any change to the portal contract — it already documents `search`; no contract edit needed.
- Any new permission, route or schema.

**Backward compatibility:** additive in effect only — `search` was already a documented, accepted
query parameter that did nothing; making it work is not a shape change for any caller. No client
currently depends on `search` being ignored.

## Current Behaviour

- `FieldSubmissionFiltersDto extends PagedFiltersDto` (`platform/enrolment/dto/FieldSubmissionFiltersDto.java:16`)
  inherits `search` from `PagedFiltersDto` (`shared/dto/PagedFiltersDto.java:31`), alongside `pillarId`,
  `stageEventStatus` and `facet`.
- `FieldSubmissionQueryService.listFieldSubmissions` (`platform/enrolment/service/FieldSubmissionQueryService.java:62-76`)
  calls `eventRepository.findFieldSubmissions(SourceChannel.PORTAL, scope.all(), pillarIds,
  filters.getPillarId(), filters.getStageEventStatus(), filters.toPageable())` — `filters.getSearch()`
  is never read anywhere in the class.
- `ParticipantStageEventRepository.findFieldSubmissions`
  (`platform/enrolment/repository/ParticipantStageEventRepository.java:32-41`) has no `search` parameter
  in its JPQL at all.
- `countFieldSubmissionsByStatus` (same file, lines 44-52) likewise has no `search` parameter.
- The portal contract (`docs/portal-api-contract.md:693`) lists `search` as a supported query param for
  `GET /field-submissions` alongside `page`, `pageSize`, `pillarId`, `stageEventStatus`, `facet` — so the
  contract and the code already disagree; this is the bug.
- **Reproduce:** on dev, `GET /field-submissions?search=faith` returns every submission in the caller's
  pillar scope, regardless of match.

## Expected Behaviour

- Given `search=<text>`, when `GET /field-submissions` is called, then only submissions whose
  enrolment belongs to a participant or organisation matching `<text>` (by name, or the participant's
  CREAW ID) are returned, within the caller's existing pillar scope.
- Given `search=<text>&facet=stageEventStatus`, when called, then the `facets.stageEventStatus` counts
  are computed over the same search-filtered rows, not the unfiltered set.
- Given no `search`, when called, then behaviour is unchanged from today (every submission in scope).
- Given a `search` matching nothing, when called, then an empty page and all-zero facet counts return
  (no error).

## Design

### Placement

No new module. The fix stays entirely inside `platform.enrolment` (tier 3), which already owns
`FieldSubmissionQueryService`, `FieldSubmissionFiltersDto` and `ParticipantStageEventRepository`. It
reuses `platform.participants.service.ParticipantDirectoryService` (tier 2, already a dependency of
this service's sibling `PillarEnrollmentQueryService`, and already injected into
`FieldSubmissionQueryService` as `participantDirectory`).

### Routes and Payloads

No route, payload shape, status code or `errorCode` changes. `GET /field-submissions` keeps its
existing request and response shapes exactly; `search` starts being honoured instead of ignored.

### Data and Schema

No schema change.

### Business Rules

| # | Rule (one testable sentence) | Service and method |
|---|---|---|
| R1 | When `search` is set, only field submissions whose enrolment's participant name, participant CREAW ID, or organisation name contains `search` (case-insensitive) are returned. | `FieldSubmissionQueryService.listFieldSubmissions` |
| R2 | When `search` is set and `facet=stageEventStatus`, the returned status counts are computed over the same search-filtered rows as the list. | `FieldSubmissionQueryService.listFieldSubmissions` / `countByStatus` |
| R3 | When `search` is absent, behaviour is byte-for-byte the same as today (every submission in the caller's pillar scope). | `FieldSubmissionQueryService.listFieldSubmissions` |

### Permissions

No change. `PARTICIPANT_READ` continues to gate `GET /field-submissions` (contract line 693;
`RoutePermissionManager.java:79`, wildcard rule on `/field-submissions/**`). Pillar narrowing is
unchanged — `access.findPillarsWith(PermissionCode.PARTICIPANT_READ)` already restricts which
`pillarIds` are joined against; the new participant/organisation id sets are resolved globally (by
name/CREAW ID, same as `PillarEnrollmentQueryService.listEnrollments` already does for the enrolment
register) and narrowed to the caller's pillars by the existing `e.pillarId in :pillarIds` clause — no
cross-pillar leak, because a match outside the caller's pillars is filtered out by that same clause.

### Audit and Logging

No change. This is a read (`GET`), not a write — no `@Auditable` write to add, and per the logging
convention ("don't log reads, request bodies or query strings"), no new log line.

### Classes to Add or Change

| Class | Change |
|---|---|
| `platform.enrolment.repository.ParticipantStageEventRepository` | Add `anyone`, `participantIds`, `organisationIds` params to the JPQL of `findFieldSubmissions` and `countFieldSubmissionsByStatus`, joined against the `Enrollment e` alias already present in both queries — mirrors `EnrollmentRepository.findRegister` (`platform/enrolment/repository/EnrollmentRepository.java:94-100`). |
| `platform.enrolment.service.FieldSubmissionQueryService` | In `listFieldSubmissions`, when `filters.hasSearch()` resolve `participantDirectory.findParticipantIdsMatching(filters.getSearch())` and `findOrganisationIdsMatching(filters.getSearch())` (empty-set-safe, as `PillarEnrollmentQueryService.orNobody` does); pass `anyone`/ids into both `findFieldSubmissions` and `countByStatus`/`countFieldSubmissionsByStatus`. |

## Safety and Privacy

- **VAWG exposure:** none beyond what's already shown — `search` only narrows which of the caller's
  already-visible submissions are returned; it introduces no new field, no new way to see a survivor's
  status, contacts or ID. The participant/organisation id resolution is the same lookup the enrolment
  register (1.5-style) already performs, scoped the same way.
- **Shared phones / channel screens:** N/A — portal-only route, not reachable from USSD/WhatsApp.
- **Masking:** N/A — no new field returned; `search` itself is a query param, never echoed back or
  logged (logging rule already forbids logging query strings).
- **Cross-pillar leak:** prevented by the existing `(:allPillars = true or e.pillarId in :pillarIds)`
  clause, unchanged by this fix — a search match outside the caller's pillars is excluded the same way
  a `pillarId`-filtered-out row is today.

## Ripple

| Item | Affected? | What changes / why not |
|---|---|---|
| Portal | Yes | `search` on `GET /field-submissions` starts working as the contract already promised; no shape change, so no portal code change is required — but the portal can now safely wire up a search box it may have been holding back. |
| Field app | No | The field app only creates stage events; it never calls `GET /field-submissions` (mobile contract line 61/490: "the portal reviews these in `/field-submissions`"). |
| Channels service | No | Not a caller of this route. |
| Reports and dashboards | No | `/field-submissions` is a review queue, not a reporting figure; no pillar-summary or donor-report metric reads from it. |
| Portal contract | No | Already documents `search` (line 693) — the contract was right; the code was wrong. No doc edit needed. |
| Mobile contract | No | Doesn't describe this route beyond the one-line pointer already there. |
| Postman collection | Yes | The existing "List VAWG field submissions" request has no `search` example today; add one asserting a match narrows the result and the facet counts shrink accordingly. |
| `creaw.sql` + `docs/sql/` | No | No schema change. |
| Permissions and role matrix | No | No permission change. |
| `RoutePermissionManager` | No | Route already mapped; no new route. |
| `RedisKeys` | No | No Redis involvement. |
| `merl.*` settings / env vars | No | No new setting. |
| Plan / architecture docs | No | No module, owner or tier change. |

**Deploy order:** backend only — no schema script, no client release required first or after. Safe to
deploy standalone.

## Test Plan

### Service Tests

| Test (behaviour) | Covers |
|---|---|
| `search` matching a participant's name narrows `findFieldSubmissions`'s resolved `participantIds`/`anyone` args, and the returned page reflects only matched rows | R1 |
| `search` matching an organisation's name resolves via `findOrganisationIdsMatching` the same way | R1 |
| `search` matching a participant's CREAW ID also narrows the result (via the existing `findParticipantIdsMatching` behaviour) | R1 |
| `search` + `facet=stageEventStatus` passes the same resolved ids/`anyone` into `countFieldSubmissionsByStatus`, so counts match the filtered set | R2 |
| No `search` set → `anyone=true` is passed exactly as before, existing `allPillarList`/`scopedList` tests in `EnrollmentServicesTest.FieldSubmissions` keep passing once their stubbed `findFieldSubmissions`/`countFieldSubmissionsByStatus` call signatures are updated for the three new arguments | R3 |
| `search` matching nothing → empty page, all-zero facet counts, no exception | R1, R2 |

Existing tests in `EnrollmentServicesTest.FieldSubmissions` (`allPillarList`, `scopedList`,
`pillarOfTheSubmission`, `review` — lines 626-689) stub `eventRepository.findFieldSubmissions(...)` and
`countFieldSubmissionsByStatus(...)` with their current argument counts; these `when(...)`/`verify(...)`
calls must be updated to the new three-extra-argument signatures or they will fail to compile/match.

### Authorization Tests

No change — `PARTICIPANT_READ` on `/field-submissions` is already covered by the existing
`RoutePermissionManagerTest` case for the wildcard rule at `RoutePermissionManager.java:79`. No new
route, so no new authorization test.

### Postman

Add a `search` example to the existing "List VAWG field submissions" request (folder: VAWG field
submissions) in `docs/api-testing/postman/creaw-merl.postman_collection.json`:
`{{baseUrl}}/field-submissions?search=<a seeded participant's name fragment>`. Assert the response's
`data.items` only contains submissions for that participant/organisation, and (if the existing request
already runs with `facet=stageEventStatus`) that the facet counts sum to the same `totalItems`.

### Real-Database Checks

- The Mockito suite proves the service passes the right arguments to the repository; it can't prove the
  JPQL itself compiles and joins correctly against real `Enrollment`/`Participant`/`Organisation` rows.
  `merl-verify` should run the new Postman search example against the dev database and confirm the
  returned rows actually match the search term, and that the facet counts equal the filtered
  `totalItems`.
- No audit row, no schema, no Redis key to check — this is a pure read-path fix.

## Verification Signature

| # | Signal | Where (Postman folder / request, SQL query, log line) | Expected |
|---|---|---|---|
| V1 | `GET /field-submissions?search=<name fragment>` on dev returns only matching rows | Postman: VAWG field submissions → "List VAWG field submissions" (with new search example) | `data.items` all belong to participants/organisations matching the search term |
| V2 | `GET /field-submissions?search=<name fragment>&facet=stageEventStatus` facet counts sum to `totalItems` | Same Postman request, facet assertion | `sum(facets.stageEventStatus.values()) == totalItems` |
| V3 | `GET /field-submissions` with no `search` is unchanged from pre-fix behaviour | Existing Postman request without `search` | Same result set as before this change |

## Open Questions

- None outstanding. Two points raised during analysis were settled with the user before drafting:
  implement `search` rather than reject it (the contract already documents it), and make the facet
  counts respect `search` too (consistent with how `pillarId` already narrows both together).
- Assumed: "participant or organisation name" search also matches the participant's CREAW ID, as a
  side effect of reusing `ParticipantDirectoryService.findParticipantIdsMatching`, which already matches
  both name and CREAW ID for the enrolment register. This is consistent with existing precedent, not a
  new behaviour decision.

## Links

- Issue: https://github.com/egrouptechlab/creaw-merl-backend-service/issues/20
- Contract sections: `docs/portal-api-contract.md:693` (field-submissions list params), `:241-242`
  (permission table)
- Related issues / PRs: none

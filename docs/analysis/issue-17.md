# #17: Add CREAW ID to VAWG enrolment rows

**Status:** DRAFT
**Issue:** https://github.com/egrouptechlab/creaw-merl-backend-service/issues/17
**Branch:** `feature/14-17-enrolment-register`
**Type:** feature
**Pillars:** VAWG (implemented pillar-generically — every pillar's register gains this field, like `participantName` already has)

<!-- Implemented together with #14 (enrolments slice), #15, #16 on this branch. -->

## Summary

Each enrolment row gains `participantCreawId`, populated the same way `participantName` already is
(a batch lookup by participant id), so the register can show it without an extra call per survivor.

## Scope

**In:** `participantCreawId` on every `GET /pillars/:pillar/enrolments` row (any pillar, not VAWG-
specific — the lookup is generic, like `participantName`).

**Out:** Search behaviour — `ParticipantDirectoryService.findParticipantIdsMatching` already matches
CREAW ID (confirmed in grounding), so `search` already works against it; this issue only adds the
display field.

**Backward compatibility:** additive — one new, always-present (possibly `null` for an
organisation-only row) response field.

## Current Behaviour

- `PillarEnrollmentResponseDto` (`platform/enrolment/dto/PillarEnrollmentResponseDto.java`) has
  `participantName` but no CREAW ID field.
- `PillarEnrollmentQueryService.toPillarResponseDtos`
  (`platform/enrolment/service/PillarEnrollmentQueryService.java:80-96`) populates
  `participantName` via `participantDirectory.findParticipantNames(...)`
  (`ParticipantDirectoryService.java:43-47`), a batch lookup by participant id. There's no
  equivalent CREAW-ID lookup.
- `Participant.creawId` already exists on the entity (confirmed in grounding); `search` already
  matches against it via `ParticipantRepository.findIdsMatching` (used by
  `findParticipantIdsMatching`) — only the **display** field is missing, exactly as the issue says.
- `EnrollmentMapper.toPillarResponseDto` (`platform/enrolment/mapper/EnrollmentMapper.java:113-134`)
  takes `participantName`/`organisationName` as separate string params and builds the DTO; there's
  no CREAW-ID param to add alongside them.

## Expected Behaviour

- Given a VAWG (or any pillar's) enrolment row with a participant, when the register is listed,
  then the row includes `participantCreawId` (the participant's CREAW ID).
- Given a row with an organisation (no participant), `participantCreawId` is `null`.

## Design

### Placement

No new module. `platform.participants` (tier 2, already a dependency) gets one new lookup method,
mirroring `findParticipantNames` exactly; `platform.enrolment` (tier 3) wires it the same way it
already wires the name lookup.

### Routes and Payloads

`GET /pillars/:pillar/enrolments` and `GET /pillars/:pillar/enrolments/{id}` — same paths, same
permission. New response field: `participantCreawId` (string, `null` for an organisation row),
alongside `participantName`.

### Data and Schema

No schema change. `Participant.creaw_id` already exists.

### Business Rules

| # | Rule (one testable sentence) | Service and method |
|---|---|---|
| R1 | Each row with a participant shows that participant's CREAW ID; a row with only an organisation shows `null`. | `PillarEnrollmentQueryService.toPillarResponseDtos` / `EnrollmentMapper.toPillarResponseDto` |

### Permissions

No change. CREAW ID is already shown to the same callers elsewhere (the participant profile route);
this isn't new exposure to anyone who couldn't already see it for this participant via
`PARTICIPANT_READ`.

### Audit and Logging

No change — read-only. CREAW ID must never appear in a log line (existing rule: never log ID
numbers); nothing in this change logs it.

### Classes to Add or Change

| Class | Change |
|---|---|
| `platform.participants.service.ParticipantDirectoryService` | New `findParticipantCreawIds(Collection<Integer> participantIds)` returning `Map<Integer, String>`, mirroring `findParticipantNames` exactly (same repository call shape, different getter). |
| `platform.enrolment.service.PillarEnrollmentQueryService` | `toPillarResponseDtos` also calls `findParticipantCreawIds` and passes the result through. |
| `platform.enrolment.mapper.EnrollmentMapper` | `toPillarResponseDto` gains a `participantCreawId` param, set on the builder. |
| `platform.enrolment.dto.PillarEnrollmentResponseDto` | New `participantCreawId` field. |

## Safety and Privacy

CREAW ID is already visible to the same callers on the participant profile (not new exposure). Per
the existing logging rule, it must never appear in a log line — checked: nothing in this change logs
row contents. No masking needed (not a phone/email/national-ID field the masking utility covers).

## Ripple

| Item | Affected? | What changes / why not |
|---|---|---|
| Portal | Yes | Register can show/search by CREAW ID without an extra per-row call. |
| Field app | No | Doesn't call this route. |
| Channels service | No | Not a caller. |
| Reports and dashboards | No | Not an aggregate figure. |
| Portal contract | Yes | `docs/portal-api-contract.md` §Enrolments — add `participantCreawId` to the `PillarEnrolment` example. |
| Mobile contract | No | Doesn't document this route. |
| Postman collection | Yes | Assert `participantCreawId` is present on the existing "VAWG register" request. |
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
| A participant row's `participantCreawId` matches the looked-up value | R1 |
| An organisation-only row's `participantCreawId` is `null` | R1 |

### Authorization Tests

No change.

### Postman

Add an assertion to the existing "VAWG register" request (or `Get the VAWG enrolment`) that
`data.items[*].participantCreawId` (or `data.participantCreawId` for the single-row request) is
present.

### Real-Database Checks

- The Mockito suite proves the wiring; it can't prove `ParticipantRepository.findByIdInAndDeletedFalse`
  actually returns the real `creaw_id` column value from MySQL. `merl-verify` should check one known
  participant's row.

## Verification Signature

| # | Signal | Where | Expected |
|---|---|---|---|
| V1 | Register rows include `participantCreawId` | Postman: "VAWG register" | Matches the participant's known CREAW ID |

## Open Questions

None — the issue flagged none, and grounding found no gaps.

## Links

- Issue: https://github.com/egrouptechlab/creaw-merl-backend-service/issues/17
- Contract sections: `docs/portal-api-contract.md` §Enrolments (lines ~610-633)
- Related issues / PRs: #14 (enrolments slice), #15, #16 — same branch, same files

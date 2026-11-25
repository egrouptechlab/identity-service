# #24: Update court-sitting outcome contract to include JUDGMENT_DELIVERED

**Status:** IMPLEMENTED — PR #32
**Issue:** https://github.com/egrouptechlab/creaw-merl-backend-service/issues/24
**Branch:** `chore/24-court-session-outcome-contract`
**Type:** chore
**Pillars:** VAWG

## Summary

`docs/portal-api-contract.md` contradicts itself: two entries for the court-session `outcome` field
list only `HELD | ADJOURNED`, while a third passage in the same document already describes the
`JUDGMENT_DELIVERED` behaviour. The code is already correct — this corrects the contract text only,
so portal engineers stop reading a value as invalid when the API already accepts it.

## Scope

**In:**
- `docs/portal-api-contract.md`: the court-sessions `outcome` field row and the outcome-enum glossary
  row, both corrected to include `JUDGMENT_DELIVERED` for court sessions.

**Out:**
- Any code change — `CourtSessionOutcome` already has `HELD, ADJOURNED, JUDGMENT_DELIVERED`
  (`src/main/java/com/egroup/creawmerl/pillars/vawg/model/CourtSessionOutcome.java:4-10`).
- `MediationSessionOutcome` and its contract entries — genuinely `HELD, ADJOURNED` only
  (`src/main/java/com/egroup/creawmerl/pillars/vawg/model/MediationSessionOutcome.java`), left untouched.

**Backward compatibility:** N/A because nothing calls this contract as code; it's documentation
describing an already-accepted value. No client behaviour changes.

## Current Behaviour

- `CourtSessionOutcome` (`src/main/java/com/egroup/creawmerl/pillars/vawg/model/CourtSessionOutcome.java:4-10`)
  has three values: `HELD`, `ADJOURNED`, `JUDGMENT_DELIVERED` — the last reachable only on a `JUDGMENT`
  sitting and the only way `LegalCase.rulingDate` gets set.
- `docs/portal-api-contract.md:887` — the court-sessions `outcome` field row — lists only
  `` `HELD \| ADJOURNED` ``, omitting `JUDGMENT_DELIVERED`.
- `docs/portal-api-contract.md:1548` — the enum glossary — has one merged row,
  `Court / mediation session outcome | HELD, ADJOURNED`, covering both session types with a single
  list, which is wrong for court sessions.
- `docs/portal-api-contract.md:858` already documents the judgment-delivered behaviour correctly:
  "…judgment delivered → `JUDGMENT_DELIVERED`…" as part of how a court session write updates
  `LegalCase.courtStatus`.
- `docs/portal-api-contract.md:818` — the mediation-sessions `outcome` field row — correctly lists
  `` `HELD \| ADJOURNED` ``, matching `MediationSessionOutcome`. Left as-is.
- The issue cites lines 814/1544/883 for these same three passages; the document has drifted a few
  lines since the issue was filed (now 887/1548/818) but the three passages are unambiguously the
  same ones — matched by content, not line number.

## Expected Behaviour

- `docs/portal-api-contract.md:887` (court-sessions `outcome` field) reads
  `` `HELD \| ADJOURNED \| JUDGMENT_DELIVERED` ``.
- The glossary entry at `docs/portal-api-contract.md:1548` is split into two rows — one for court
  sessions, one for mediation sessions — so each lists only the values its own enum actually has:
  - `Court session outcome | HELD, ADJOURNED, JUDGMENT_DELIVERED`
  - `Mediation session outcome | HELD, ADJOURNED`
- `docs/portal-api-contract.md:818` (mediation-sessions `outcome` field) is unchanged.
- No other line changes. No code, schema, route, or test changes.

## Design

### Placement

N/A because this is a documentation-only correction; no module, route or table is touched.

### Routes and Payloads

N/A because no route or payload changes — the contract text is corrected to match behaviour the API
already has.

### Data and Schema

No schema change.

### Business Rules

N/A because no service logic changes. The rule already exists in code
(`CourtSessionOutcome.JUDGMENT_DELIVERED`, reachable only on a `JUDGMENT` sitting) and is already
covered by existing service tests for court-session creation/update.

### Permissions

N/A because no route or permission changes.

### Audit and Logging

N/A because no write path changes.

### Classes to Add or Change

| Class | Change |
|---|---|
| — | None — docs only |

## Safety and Privacy

None found. This changes documentation text describing an enum's allowed values; it exposes no
survivor data, contacts, IDs, or anything not already in the contract.

## Ripple

| Item | Affected? | What changes / why not |
|---|---|---|
| Portal | No | Behaviour doesn't change — the API already accepts `JUDGMENT_DELIVERED`; the contract now says so |
| Field app | No | Mobile contract has no court-session route at all (field app doesn't submit court sessions) |
| Channels service | No | Doesn't touch VAWG court sessions |
| Reports and dashboards | No | No figure or query changes |
| Portal contract | Yes | `docs/portal-api-contract.md:887` and `:1548` corrected (see Expected Behaviour) |
| Mobile contract | No | No court-session outcome entry exists there to correct |
| Postman collection | No | Existing example bodies use `HELD`/`ADJOURNED` already; no enum-value documentation to update there |
| `creaw.sql` + `docs/sql/` | No | No schema change |
| Permissions and role matrix | No | No permission change |
| `RoutePermissionManager` | No | No route change |
| `RedisKeys` | No | No key change |
| `merl.*` settings / env vars | No | No setting change |
| Plan / architecture docs | No | Doesn't change ownership, tiers or cross-cutting rules |

**Deploy order:** N/A — a documentation-only change; no deploy sequencing needed.

## Test Plan

### Service Tests

N/A because no service behaviour changes. `CourtSessionOutcome.JUDGMENT_DELIVERED`'s existing
behaviour (only reachable on a `JUDGMENT` sitting, setting `rulingDate`) is already covered by
existing court-session service tests, which this change doesn't touch.

### Authorization Tests

N/A because no route or permission changes.

### Postman

N/A — no new or changed request; existing example bodies are unaffected.

### Real-Database Checks

N/A — no code or schema change to verify against a running database.

## Verification Signature

| # | Signal | Where (Postman folder / request, SQL query, log line) | Expected |
|---|---|---|---|
| V1 | Contract text review | `docs/portal-api-contract.md` lines 887 and 1548 (now two rows) | Court-session `outcome` lists `HELD \| ADJOURNED \| JUDGMENT_DELIVERED`; mediation-session entry still lists only `HELD, ADJOURNED` |

## Open Questions

- **Assumed:** split the merged glossary row (`docs/portal-api-contract.md:1548`) into two separate
  rows — "Court session outcome" and "Mediation session outcome" — rather than appending a
  parenthetical to the single merged row. This matches the existing pattern at the field-level rows
  (818 mediation, 887 court are already two separate rows) and is the only way to state each enum's
  correct value list without re-introducing the contradiction the issue is about.

## Links

- Issue: https://github.com/egrouptechlab/creaw-merl-backend-service/issues/24
- Contract sections: `docs/portal-api-contract.md:818`, `:858`, `:887`, `:1548`
- Related issues / PRs: none

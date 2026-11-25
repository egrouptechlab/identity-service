# #{N}: {Issue title}

**Status:** DRAFT
**Issue:** {issue URL}
**Branch:** `feature/{N}-{slug}`
**Type:** feature | bug | change | chore
**Pillars:** {list}

<!-- Status moves to "IMPLEMENTED — PR #{number}" when merl-implement opens the PR.
     The headings below are a fixed contract: merl-implement, merl-review-pr, merl-verify and
     merl-sdlc find content by their exact text. Fill them; never rename, reorder or remove one.
     Write "N/A because …" where a section doesn't apply. -->

## Summary

<!-- Two or three sentences: what changes for whom, and why. -->

## Scope

**In:**
-

**Out:**
-

**Backward compatibility:** <!-- additive / breaking, and for whom -->

## Current Behaviour

<!-- From the code just read, with path:line. For a bug: the contract line and the code line that
disagree, and steps to reproduce. -->

## Expected Behaviour

<!-- Observable behaviour after the change. Mirrors the issue's acceptance criteria. -->

## Design

### Placement

<!-- Owning module and tier; why there. New module? Then its tier and TIERS entry. -->

### Routes and Payloads

<!-- Each route: method, path, permission code, request fields (type, required, rules), response
shape, status codes and errorCodes. Contract style. -->

### Data and Schema

<!-- Columns/tables/indexes/seeds; enum vs table vs config list; existing rows; soft deletes.
Name the script: docs/sql/YYYY-MM-DD-<what>.sql, and the creaw.sql change. "No schema change" if none. -->

### Business Rules

| # | Rule (one testable sentence) | Service and method |
|---|---|---|
| R1 | | |

### Permissions

<!-- Code per route; pillar narrowing; what a caller without the code gets (401/403/404);
safeguards (maker-checker, coversAccessOf). Role-matrix change? -->

### Audit and Logging

<!-- Which writes are audited, @Auditable payloadIndex (stored in full, never credentials). Log lines with level. -->

### Classes to Add or Change

| Class | Change |
|---|---|
| | |

## Safety and Privacy

<!-- VAWG exposure, contacts, ID numbers, shared phones, masking, exports, logs. Each with how it's
prevented. "None found" only after checking each. -->

## Ripple

| Item | Affected? | What changes / why not |
|---|---|---|
| Portal | | |
| Field app | | |
| Channels service | | |
| Reports and dashboards | | |
| Portal contract | | |
| Mobile contract | | |
| Postman collection | | |
| `creaw.sql` + `docs/sql/` | | |
| Permissions and role matrix | | |
| `RoutePermissionManager` | | |
| `RedisKeys` | | |
| `merl.*` settings / env vars | | |
| Plan / architecture docs | | |

**Deploy order:** <!-- script, backend, then which clients -->

## Test Plan

### Service Tests

| Test (behaviour) | Covers |
|---|---|
| | R1 |

### Authorization Tests

<!-- Per route: the RoutePermissionManagerTest case for its code, and any refusal (POST/DELETE an area
lacks). Pillar narrowing (another pillar's row → 404) is a service test above. No controller binding,
architecture or characterisation tests. -->

### Postman

<!-- New or changed requests, the folder each goes in, and the tests each asserts. -->

### Real-Database Checks

<!-- What the Mockito suite can't prove for this change (JPQL, unique keys, the script, audit rows,
rollback) and how merl-verify checks each. -->

## Verification Signature

<!-- What merl-verify must observe to call the change proven. One row per signal. -->

| # | Signal | Where (Postman folder / request, SQL query, log line) | Expected |
|---|---|---|---|
| V1 | | | |

## Open Questions

<!-- Unanswered items, assumptions made (marked "assumed"), and answers the user skipped. -->

## Links

- Issue:
- Contract sections:
- Related issues / PRs:

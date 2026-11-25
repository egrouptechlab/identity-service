# #{N}: {Issue title}

**Status:** DRAFT
**Issue:** {issue URL}
**Branch:** `feature/{N}-{slug}`
**Type:** feature | bug | change | migration | chore
**Spec features:** {e.g. ONB-05, X-04}

<!-- Status moves to "IMPLEMENTED — PR #{number}" when psp-implement opens the PR.
     The headings below are a fixed contract: psp-implement, psp-review-pr, psp-verify and psp-sdlc
     find content by their exact text. Fill them; never rename, reorder or remove one.
     Write "N/A because …" where a section doesn't apply. -->

## Summary

<!-- Two or three sentences: what changes, for which caller, and why. -->

## Scope

**In:**
-

**Out:**
-

**Backward compatibility:** <!-- for the portal frontend, for existing stored rows -->

## Current Behaviour

<!-- From the code and schema just read, with path:line or spec/schema section. For a bug: the
spec line that disagrees and the code line (or missing column) that causes it, with steps to
reproduce. -->

## Expected Behaviour

<!-- Observable behaviour after the change. Mirrors the issue's acceptance criteria. -->

## Design

### Placement

<!-- Module/package, entity/repository/service/controller classes to add or change. -->

### Routes

<!-- Each route: method, path, permission code, request fields (type, required, format rule),
response shape (exact JSON keys), status and error codes. Mark each EXISTS (spec section) or NEW
(spec updated in this change). -->

### Schema

<!-- Every column/table the design needs: exists in identity.sql (cite it) or needs a migration
(file name, columns, types, constraints — confirmed with the user). -->

### Business Rules

| # | Rule (one testable sentence) | Enforced in (controller / service / repository / schema constraint) |
|---|---|---|
| R1 | | |

### Permissions

<!-- Code per route; separation-of-duties rules and how the refusal reads (code + message). -->

### Writes, Audit and Logging

<!-- Required reasons, the audit_log action name
(references/domain.md catalogue), error codes returned. -->

### Files to Add or Change

| File | Change |
|---|---|
| | |

## Money and Data Protection

<!-- Amount types end to end, fees/limits from the owning service, masked/secret fields, phone
lookup transport. Each with how it's ensured. "None found" only after checking each. -->

## Ripple

| Item | Affected? | What changes / why not |
|---|---|---|
| Portal frontend | | |
| Collection/payout services | | |
| `docs/Merchant Onboarding API — Backend Spec.md` | | |
| `identity.sql` / a migration | | |
| `references/schema.md`, `onboarding-checklist.md` | | |
| README / env vars / CI | | |

**Release order:** <!-- this service on development/dev, portal frontend verifies, production -->

## Test Plan

### Business Logic Tests

<!-- Rules only: money, permissions, separation of duties, validation, schema constraints. -->

| Test (behaviour) | File | Covers |
|---|---|---|
| | | R1 |

### Permission Tests

<!-- Per route: holder can, non-holder gets 403; maker-checker refusal with its code. -->

### Not Provable by the Suite

<!-- What needs a real MySQL, a live portal call, or Flyway turned on to prove, and how
psp-verify checks it (curl/Postman against a running instance, or a stated limitation). -->

## Verification Signature

<!-- What psp-verify must observe to call the change proven. One row per signal. -->

| # | Signal | Where (request, or test/command) | Expected |
|---|---|---|---|
| V1 | | | |

## Open Questions

<!-- Unanswered items, assumptions (marked "assumed"), migrations not yet written. -->

## Links

- Issue:
- Spec sections:
- Related issues / PRs:

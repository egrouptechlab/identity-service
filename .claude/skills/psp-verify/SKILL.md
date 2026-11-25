---
name: psp-verify
description: Use when an onboarding backend change needs proof that it works against a running instance (after implementation or review, before marking a PR ready), or when asked to verify, smoke-test, curl or check a branch's routes per permission.
argument-hint: "<issue-number | PR-number> [--live <non-production DB/host>]"
model: sonnet
effort: medium
---

# Verify an onboarding backend change against a running instance

Prove the change works where unit/slice tests can't reach: a real MySQL constraint, the actual
envelope byte-for-byte, permissions and masking across real requests, and (optionally) a
live non-production database. Mechanical work: gate, start, call the routes, match against the
spec's Verification Signature, report.
**REQUIRED BACKGROUND:** psp-platform (`references/testing.md`, `references/api-conventions.md`).

> **GitHub account rule:** resolve `REPO` and `OWNER` and run the identity check in psp-platform →
> GitHub before any `gh` call. Every `gh` command carries `GH_TOKEN=$(gh auth token --user "$OWNER")`
> and `--repo "$REPO"`. Never a bare `gh`, never `gh auth switch`.

## Step 0: Prerequisites

Check all, report every missing one at once, and stop with `BLOCKED` if any is missing:

| Need | Check |
|---|---|
| On the change's branch | `git branch --show-current` matches `feature/{N}-*` / `fix/{N}-*` or the PR head |
| The spec | `docs/analysis/issue-{N}.md` with a `## Verification Signature` table |
| Java 25 and Gradle wrapper | `./gradlew --version` |
| A reachable MySQL and Redis for the profile you'll run (`local`/`dev`) | connection succeeds, or the user supplies one |
| A way to authenticate a request as each signature row's caller | an existing session-seeding path, a demo account, or ask the user how — **don't invent a login flow that isn't built** |
| GitHub access (for posting) | the identity check |

No spec: verify against the issue's acceptance criteria and say so in the report. **If no local
profile/database story exists yet** (`application-local.yml` doesn't exist as of this skill's last
rewrite — confirm it still doesn't before assuming), say so and ask the user for a way to run the
app rather than guessing at environment variables.

## Step 1: The data must not be production (hard gate)

- Default is a local or dev database the user points you at. `--live <host>` or an existing
  non-local configuration: the database must be local or one the user names as non-production **in
  this run**. Anything that looks like production, or no answer → stop and ask for a safe target.
  Never verify against production data, whatever the reason given. Never perform a KYB approval,
  feature change, or API-key rotation against a shared environment without the user's yes for that
  specific action.

## Step 2: Gate

```bash
./gradlew --no-daemon test
```

Failure → `ISSUES FOUND` with the failing step and output; stop.

## Step 3: Start the app

```bash
./gradlew bootRun > /tmp/psp-verify-{N}.log 2>&1 &
```

Wait until `curl -s -o /dev/null -w '%{http_code}' http://localhost:8081/actuator/health/readiness`
returns `200` (give up after 2 minutes; actuator's port is `MANAGEMENT_PORT`, default `8081`, per
`application.yml`). A failed start is `ISSUES FOUND` with the log's first error.

## Step 4: Call the routes, caller by caller

For each row of the Verification Signature and each item in the spec's Test Plan → Not Provable
by the Suite:

1. Authenticate as the row's caller (the session-seeding path confirmed in Step 0).
2. Send the request with `curl`; observe what the row expects — status code, `errorCode`, the `data` shape against
   the spec's JSON example.
3. For every changed route also check, once:
   - **Permission:** the same request without the permission code (or without a token) gets 403
     `FORBIDDEN` / 401, never a 200 with less data.
   - **Masking:** the response never contains `*_hash`, `*_enc`, or a secret outside the one-time
     display.
   - **Audit:** one new `audit_log` row per successful write, with the right `action`, in the same
     transaction (query the database directly if reachable, or confirm indirectly through
     `GET .../audit-logs` once that route exists).
4. After 2–3 failed attempts at a step, stop and ask rather than loop.

## Step 5: Match against the Verification Signature

Each row: **OBSERVED** (seen as expected), **WRONG** (seen, different) or **ABSENT** (couldn't be
exercised — e.g. needs a downstream service this environment doesn't have). Also scan
`/tmp/psp-verify-{N}.log` for stack traces and for any phone number, account number, secret or
token appearing in a log line (a data-exposure finding).

| Result | When |
|---|---|
| `CLEAN` | Gate green, app started, every signature row OBSERVED, permission/masking/audit checks pass, no exposure in the log |
| `INCONCLUSIVE` | Nothing wrong, but a row is ABSENT (e.g. needs a downstream service not available here). **Not a pass** |
| `ISSUES FOUND` | Any WRONG row, gate failure, failed start, a stack trace, or exposure |
| `BLOCKED` | A prerequisite or the data gate stopped the run |

A failure on a route this change doesn't touch: check it on `origin/development`; failing there too
→ note it as pre-existing.

## Step 6: Stop and report

1. Stop the app (`kill` the `bootRun` process).
2. Fill `report-template.md` into the scratchpad.
3. **Ask once before posting**, then the summary on the PR and the full report on the issue, first
   line exactly `[psp-verify] Overall result: {RESULT}`:
   ```bash
   GH_TOKEN=$(gh auth token --user "$OWNER") gh pr comment {n} --repo "$REPO" --body-file <scratchpad>/verify-summary.md
   GH_TOKEN=$(gh auth token --user "$OWNER") gh issue comment {N} --repo "$REPO" --body-file <scratchpad>/verify.md
   ```
4. Comments carry demo data only: no real merchant data, secrets or tokens. Request/response
   excerpts in the report must already be masked/redacted as the route would mask them.

## Step 7: Summary

Result, each signature row's status, failures with caller, route, request and what was seen, and
next: `CLEAN` → ready for `gh pr ready` (psp-sdlc offers it); `INCONCLUSIVE` → the ABSENT rows and
what would exercise them; `ISSUES FOUND` → back to `/psp-implement {N}`.

## Rules

- Never verify against production data.
- `INCONCLUSIVE` is never reported as a pass.
- Don't edit code here. A fix goes back through psp-implement, then review and verify again.

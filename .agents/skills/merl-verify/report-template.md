[merl-verify] Overall result: {CLEAN | INCONCLUSIVE | ISSUES FOUND | BLOCKED}

# Verification: #{N} {title} (PR #{n})

**Commit:** {sha} · **Database:** {local host:port, never a shared one} · **Spec:** `docs/analysis/issue-{N}.md` | none

{One or two sentences: what was proven, and what wasn't.}

## Verification Signature

| # | Signal | Status | Evidence |
|---|---|---|---|
| V1 | {from the spec} | OBSERVED / WRONG / ABSENT | {newman request + assertion, SQL result, log line} |

## Gates

| Gate | Result |
|---|---|
| `./gradlew build` | |
| `docs/creaw.sql` + development scripts | |
| Branch scripts, first run | |
| Branch scripts, second run (re-runnable) | |
| App start (Hibernate validate) | |
| newman: folders {list} | {passed}/{total} requests, {failed} failed |
| Real-database checks | |
| App log: ERROR lines / privacy | |

## Failures

| Where | Expected | Got | This change or pre-existing? |
|---|---|---|---|

## Not exercised

{ABSENT rows and what request or data would exercise them. "None" if none.}

## Artefacts

`build/verify/newman.json`, `build/verify/app.log` (local only; not attached, may contain test data).

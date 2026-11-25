[psp-review-pr] Result: {CLEAN | ISSUES FIXED | ISSUES DEFERRED | BLOCKED}

# Review: #{N} {title} (PR #{n})

**Mode:** self-review | peer review · **Reviewed:** {commit sha} · **Spec:** `docs/analysis/issue-{N}.md` | none · **Features:** {ids}

{One or two sentences: overall judgement and the most important thing to know.}

## Traceability

| Spec item | Evidence | Status |
|---|---|---|
| R1 {rule} | `{file} › {test name}` | ✅ / ❌ no test |
| `{METHOD} {route}` | spec JSON example § · entity/repository | ✅ / ❌ {mismatch} |
| Schema: `{table.column}` | `identity.sql` / migration file | ✅ / ❌ {missing} |
| Ripple: {item} | {where in the diff} | ✅ / ❌ |

## Findings

### Fixed

| Sev | Where | Problem → fix | Commit |
|---|---|---|---|

### Suggested (peer review, not applied)

| Sev | Where | Problem | Failure scenario | Suggested fix |
|---|---|---|---|---|

### Deferred (CRITICAL the author chose not to fix)

| Where | Problem | Failure scenario | Why deferred |
|---|---|---|---|

### Skipped (INFORMATIONAL)

| Where | Problem | Reason |
|---|---|---|

## Lens observations

{By lens: backend engineering, payments operations. "None" if none.}

## Not proven by the suite

{A real MySQL constraint, a live portal call, Flyway disabled — whichever apply. psp-verify checks
these where it can.}

## Gates

- `./gradlew --no-daemon test`: {passed | failed: summary}

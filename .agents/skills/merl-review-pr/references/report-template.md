[merl-review-pr] Result: {CLEAN | ISSUES FIXED | ISSUES DEFERRED | BLOCKED}

# Review: #{N} {title} (PR #{n})

**Mode:** self-review | peer review · **Reviewed:** {commit sha} · **Spec:** `docs/analysis/issue-{N}.md` | none

{One or two sentences: overall judgement and the most important thing to know.}

## Traceability

| Spec item | Evidence | Status |
|---|---|---|
| R1 {rule} | `{TestClass#method}` | ✅ / ❌ no test |
| `{METHOD} {route}` | permission rule and test · contract § · Postman request | ✅ / ❌ {missing} |
| Ripple: {item} | {where in the diff} | ✅ / ❌ |
| Schema: {change} | `creaw.sql` · `docs/sql/{script}` · entity | ✅ / ❌ |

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

{Real issues outside the checklist, by lens. "None" if none.}

## Not proven by the suite

{JPQL, scripts, audit rows, rollback, whichever this change relies on. merl-verify checks these.}

## Gates

- `./gradlew build`: {passed | failed: summary}

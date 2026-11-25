[psp-verify] Overall result: {CLEAN | INCONCLUSIVE | ISSUES FOUND | BLOCKED}

# Verification: #{N} {title} (PR #{n})

**Commit:** {sha} · **Database:** local | dev | live ({non-production host}) · **Spec:**
`docs/analysis/issue-{N}.md` | none

{One or two sentences: what was proven, and what wasn't.}

## Verification Signature

| # | Signal | Caller | Status | Evidence |
|---|---|---|---|---|
| V1 | {from the spec} | {permission/role} | OBSERVED / WRONG / ABSENT | {request, response excerpt — masked} |

## Route checks

| Route | Permission | Masking | Audit row |
|---|---|---|---|
| {method path} | ✅/❌ | ✅/❌ | ✅/❌ |

## Gates

| Gate | Result |
|---|---|
| `./gradlew --no-daemon test` | |
| App start (`/actuator/health/readiness`) | |
| App log: errors / exposure | |

## Failures

| Where (caller · route · request) | Expected | Got | This change or pre-existing? |
|---|---|---|---|

## Not exercised

{ABSENT rows and what would exercise them (a downstream service, a seeded account). "None" if none.}

## Artefacts

App log: `/tmp/psp-verify-{N}.log` (local only; not attached — excerpt only, masked).

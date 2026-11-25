## What changes

<!-- Two or three sentences in plain words: what callers can now do, or what's fixed. -->

Closes #{N} · Spec: `docs/analysis/issue-{N}.md` · Features: {ONB-05, …}

## How

<!-- Bullets: routes, entities/services touched, migration if any. Point at the main files. -->

## Schema

<!-- Migration added, or "None — no schema change". -->

## Ripple

| Item | Change |
|---|---|
| Spec document | |
| `references/schema.md` / `onboarding-checklist.md` | |
| Portal frontend | |
| Collection/payout services | |

## Before deploying

<!-- A migration that must run first; new environment variables. "Nothing" if none. -->

## Tests

- `./gradlew --no-daemon test`: {passed / output}
- New tests: {files}
- **Not proven by the suite:** {a real MySQL constraint, a live portal call, Flyway disabled,
  whichever apply}; checked by psp-verify.

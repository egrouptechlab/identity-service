## What changes

<!-- Two or three sentences in plain words: what a portal user, field officer or caller can now do. -->

Closes #{N} · Spec: `docs/analysis/issue-{N}.md`

## How

<!-- Bullets: routes, rules, data. Point at the main classes. -->

## Ripple

| Item | Change |
|---|---|
| Portal | |
| Field app | |
| Channels service | |
| Contracts | |
| Postman | |
| Reports | |

## Before deploying

<!-- Schema scripts to run on dev/prod and in what order; new env variables; permission seeds.
"Nothing" if none. -->

## Tests

- `./gradlew build`: {passed / output}
- New tests: {classes}
- **Not proven by the suite:** {JPQL, scripts, audit rows, rollback — whichever apply}; checked by
  merl-verify.

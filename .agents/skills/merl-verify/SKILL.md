---
name: merl-verify
description: Use when a CREAW MERL backend change needs proof that it works on a running app and a real database (after implementation or review, before marking a PR ready), or when asked to verify, smoke-test or run Postman/newman against a branch.
argument-hint: "<issue-number | PR-number>"
model: sonnet
effort: medium
---

# Verify a MERL change on a running app

Prove the change works where the Mockito suite can't reach: a real MySQL schema, real JPQL, the audit
listener, the `docs/sql/` script, and the HTTP contract end to end through Postman. Mechanical work:
build, start, run, match results against the spec's Verification Signature, report.
**REQUIRED BACKGROUND:** merl-platform (`references/testing.md` has the local run steps).

> **GitHub account rule:** before any `gh` call, run the identity check in merl-platform → GitHub;
> it must print `egrouptechlab`, otherwise stop. Every `gh` command carries the `egrouptechlab`
> token, as written below. Never a bare `gh`, never `gh auth switch`, never another account.

## Step 0: Prerequisites

Check all, report every missing one at once, and stop with result `BLOCKED` if any is missing:

| Need | Check |
|---|---|
| On the change's branch | `git branch --show-current` matches `feature/{N}-*` / `fix/{N}-*` (or the PR's head) |
| The spec | `docs/analysis/issue-{N}.md` with a `## Verification Signature` table |
| Java 25 | `java -version` |
| `newman` | `newman --version` (needs Node.js: `npm i -g newman`) |
| `mysql` client | `mysql --version` |
| `application-local.yml` | exists in `src/main/resources/` with `merl.auth.fixed-code: "123456"` |
| GitHub access (for posting) | `GH_TOKEN=$(gh auth token --user egrouptechlab) gh repo view egrouptechlab/creaw-merl-backend-service`. Prefix every `gh` command in this skill the same way |

No spec: verify against the issue's acceptance criteria, and say so in the report.

## Step 1: The database must be isolated (hard gate)

Read the effective `DB_URL` (environment, else `application-local.yml`) and Redis host. **The local
profile's defaults point at the shared development server.** Postman resets the admin password and
creates and deletes data, and the schema step rewrites tables.

- Host is `localhost`, `127.0.0.1` or a local container → continue.
- Anything else → stop and ask for a local database. Offer:
  ```bash
  docker run -d --name merl-verify-mysql -e MYSQL_ROOT_PASSWORD=verify -e MYSQL_DATABASE=creaw_merl_platform -p 3307:3306 mysql:8
  docker run -d --name merl-verify-redis -p 6380:6379 redis:7
  ```
  and run with `DB_URL=jdbc:mysql://localhost:3307/creaw_merl_platform?serverTimezone=UTC`,
  `REDIS_PORT=6380`. Never continue against a non-local host, whatever the reason given.

## Step 2: Build

```bash
./gradlew build
```

Failure → result `ISSUES FOUND`, report the failing tests, stop.

## Step 3: Prepare the schema

1. **Ask before loading** (it drops and recreates tables in the target database):
   load `docs/creaw.sql`, then every `docs/sql/` script **on `origin/development`** in date order.
2. Run the scripts this branch adds (`git diff --name-only origin/development...HEAD -- docs/sql/`),
   **twice**. The second run must not fail or change data (re-runnable).
3. Load `docs/api-testing/postman/qa-accounts.sql`.

A script error is `ISSUES FOUND`.

## Step 4: Start the app

Start in the background, logging to `build/verify/app.log`:

```bash
mkdir -p build/verify
SPRING_PROFILES_ACTIVE=local ./gradlew bootRun > build/verify/app.log 2>&1
```

Poll `curl -s localhost:8081/actuator/health` until `"status":"UP"` (give up after 3 minutes).
Startup itself is a check: Hibernate `validate` fails on any entity/schema mismatch. A failed start is
`ISSUES FOUND` with the log's first error.

## Step 5: Run Postman

From the spec's Verification Signature and Postman section, pick the affected folders. Always include
`0`, `1` and `11` first (password, sign-in, reference data); add `24` last to clean up.

```bash
newman run docs/api-testing/postman/creaw-merl.postman_collection.json \
  --env-var baseUrl=http://localhost:8080/api/v1 \
  --folder "0. Setup: set the admin's password" --folder "1. Sign-in, tokens and profile" \
  --folder "11. Re-authentication and reference data" --folder "<affected folder>" \
  --folder "25. Clean-up and sign-out" \
  --reporters cli,json --reporter-json-export build/verify/newman.json
```

Check exact folder names in the collection first. If a domain folder needs a role the admin lacks,
set `readerUsername`/`readerPassword` from the QA accounts table in the Postman README.

## Step 6: Real-database checks

Run each check in the spec's **Real-Database Checks** section, read-only, with `mysql`. Typical:

```sql
SELECT action, entity_type, endpoint, performed_by FROM audit_logs ORDER BY id DESC LIMIT 10;
```

- an audit row per write, `endpoint` a route template, payload without secrets;
- the new columns populated as specified; soft-deleted rows excluded from lists.

## Step 7: Match against the Verification Signature

For each signature row: **OBSERVED** (seen, as expected), **WRONG** (seen, different) or **ABSENT**
(never exercised).

Also scan `build/verify/app.log` for `ERROR` lines and stack traces during the run, and for any phone
number, email, token or code in a log line (a privacy finding).

| Result | When |
|---|---|
| `CLEAN` | Build green, scripts ran twice, app started, every signature row OBSERVED, no unexpected newman failure, no ERROR or privacy finding |
| `INCONCLUSIVE` | Nothing wrong, but a signature row is ABSENT (not exercised), or newman couldn't run and the user accepted that. **Not a pass** |
| `ISSUES FOUND` | Any WRONG row, failing newman test, script error, failed start, ERROR line or privacy finding |
| `BLOCKED` | A prerequisite or the isolation gate stopped the run |

A newman failure in a folder this change doesn't touch: rerun that folder on `origin/development`'s
build. Fails there too → note it as pre-existing, not this change's issue.

## Step 8: Stop and report

1. Stop the app (end the background task); leave the containers unless the user asks to remove them.
2. Fill `report-template.md` into the scratchpad.
3. **Ask once before posting**, then post the summary on the PR and the full report on the issue,
   first line exactly `[merl-verify] Overall result: {RESULT}`:
   ```bash
   GH_TOKEN=$(gh auth token --user egrouptechlab) gh pr comment {n} --body-file <scratchpad>/verify-summary.md
   GH_TOKEN=$(gh auth token --user egrouptechlab) gh issue comment {N} --body-file <scratchpad>/verify.md
   ```
4. Comments carry no secrets, tokens or personal data (QA accounts and invented data only).

## Step 9: Summary

Result, each signature row's status, failures with the request and assertion, and what to do next:
`CLEAN` → ready for `GH_TOKEN=$(gh auth token --user egrouptechlab) gh pr ready` (merl-sdlc offers it); `INCONCLUSIVE` → name the ABSENT rows and
the Postman request or data that would exercise them; `ISSUES FOUND` → back to `/merl-implement {N}`.

## Rules

- Never run against a database or Redis that isn't isolated and local.
- `INCONCLUSIVE` is never reported as a pass.
- Don't edit code here. A fix goes back through merl-implement, then review and verify again.

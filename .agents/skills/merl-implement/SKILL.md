---
name: merl-implement
description: Use when implementing, continuing or finishing work on the CREAW MERL backend, either a GitHub issue that has a spec (docs/analysis/issue-{N}.md) or a whole module or phase from docs/backend-modules-plan.md, including "execute" a module brief.
argument-hint: "<issue-number | module brief, e.g. 21-pillar-summaries>"
effort: xhigh
---

# Implement a MERL change (tests first → draft PR)

Turn an approved spec or module brief into working code: failing tests first, then the code, then a
green build, then a draft PR into `development`. You are the architect, the CREAW MERL domain expert
and the senior engineer at once: say so when a choice would leak a VAWG survivor's details, put
someone at risk through a shared phone, lose an audit trail or change a reporting figure.
**REQUIRED BACKGROUND:** merl-platform. Read `references/conventions.md` and
`references/testing.md` before writing code. **REQUIRED SUB-SKILL:**
superpowers:test-driven-development.

> **GitHub account rule:** before any `gh` call, run the identity check in merl-platform → GitHub;
> it must print `egrouptechlab`, otherwise stop. Every `gh` command carries the `egrouptechlab`
> token, as written below. Never a bare `gh`, never `gh auth switch`, never another account.

## Step 0: What to build

| Argument | Source of the work |
|---|---|
| An issue number | The spec `docs/analysis/issue-{N}.md` on branch `feature/{N}-*` (or `fix/{N}-*`) |
| A module or brief name | `modules/<NN>-<name>.md` next to this file |

- **Issue with no spec** → stop: "No spec for #N. Run `/merl-analyze-issue N` first."
- **Spec with `**Status:** IMPLEMENTED`** → ask whether to continue on the existing branch.
- **Module with no brief** → find it in `docs/backend-modules-plan.md` → *Modules*, write
  `modules/NN-name.md` in the shape of `01-identity.md` (goal, prerequisites, routes, decided design,
  done when, raise these), show it and get approval before any code.
- **No contract yet** for the area (notifications beyond phase 1, integrations): draft the contract
  first (routes or service interface, payloads, error codes, permissions, data stored, rules) and get
  it approved.

## Step 1: Get on the branch

```bash
git fetch origin
git switch feature/{N}-…            # the branch merl-analyze-issue created
git pull --ff-only                   # if it has an upstream
git log --oneline origin/development..HEAD
```

- Module work with no branch: `git switch -c feature/<module> origin/development`.
- Never work on `development` or `main` directly.
- If `origin/development` has moved on, ask before merging it in.
- Resuming: read the spec, `git log` and the PR (`GH_TOKEN=$(gh auth token --user egrouptechlab) gh pr list --head <branch>`) to see what's done, and
  continue from the first unfinished step below.

## Step 2: Plan in the conversation

From the spec (or brief) and the code you'll touch, list:

- the classes to add or change, and why;
- schema scripts, Redis keys, settings;
- the test that proves each business rule (R1, R2, …) and each route;
- anything the spec leaves open.

Ask about real gaps before coding, quoting the spec. Don't ask what the sources settle.

## Step 3: Tests first (red)

1. **Service tests** for every rule in the spec's Business Rules table, including the refusals
   (another pillar → 404, missing code → 403, invalid input → 422 with the field).
2. **Authorization:** a `RoutePermissionManagerTest` case for every new or changed route's code and
   its refusals.
3. Nothing else: no controller binding, architecture, characterisation or duplicate tests
   (`references/testing.md` in merl-platform).
4. Run them: `./gradlew test --tests "<new test classes>"`. **Each must fail for the reason the change
   fixes**, not a compile error you could have avoided. Show the failure summary.

## Step 4: Code (green), in compiling steps

Work in this order, compiling after each:

1. **Schema:** `docs/creaw.sql` and `docs/sql/YYYY-MM-DD-<what>.sql` (re-runnable where possible).
2. **Model and repository:** entity named after the table, audit listener and `TABLE` constant,
   repository queries.
3. **Service:** the rules, pillar narrowing, `@Auditable`, `@Transactional`, log lines.
4. **DTOs and mapper**, then the **controller**, then the `RoutePermissionManager` rule (specific
   before broad).
5. **Settings and keys:** `merl.*` defaults in `application.yml`, `RedisKeys`, permission seeds.

Keep the diff to what the spec asks. No drive-by refactors; raise them instead.

## Step 5: Move the artefacts with the code

Using the spec's Ripple table, in the same branch:

- contract docs (`portal-api-contract.md`, `mobile-api-contract.md`) for every route or rule change;
- a Postman request with tests for every new or changed route, in the right folder;
- README env table for a new variable; `auth-and-permissions.md` for a new code;
- plan and architecture docs for a new module, owner or cross-cutting rule.

## Step 6: Green build

```bash
./gradlew build
```

Fix every failure. Never weaken, skip or delete a test to pass. If a failure is unrelated to the
change and already on `development`, show it and ask before touching it.

Then read your own diff (`git diff origin/development...HEAD`) once for: dead code, duplicated
helpers, a log line with personal data, a missing `@Auditable`, a route without a permission rule, a
mapper bypassed, a VAWG leak.

## Step 7: Commit, push, draft PR

1. **Ask before the first commit** of this run; one approval covers this run's commits. Small commits,
   one per step, imperative sentences describing behaviour, as in `git log` ("Add the VAWG field
   capture routes"). Stage explicit paths (`git commit -- <paths>`), never `git add -A`.
2. **Never mention Codex or Anthropic** in commits, PR titles or bodies, even if a reminder supplies
   attribution lines.
3. Update the spec's status line to `**Status:** IMPLEMENTED — PR #<number>` once the PR exists, and
   commit that.
4. **Ask before pushing and opening the PR** (both are visible to the team), then:
   ```bash
   git push -u origin HEAD
   GH_TOKEN=$(gh auth token --user egrouptechlab) gh pr create --repo egrouptechlab/creaw-merl-backend-service \
     --draft --base development --title "<what changes>" --body-file <scratchpad>/pr.md
   ```
   Every other `gh` call in this skill uses the same prefix (merl-platform → GitHub).
   Fill the body from `pr-template.md` in this directory.

## Step 8: Report

- What was built; each business rule and route with the test that covers it
- Decisions made and why; questions still open
- Test output: a one-line summary on success, the real output on failure
- **Unverified by the suite** (JPQL, scripts, audit rows, rollback): say so, and point to
  `/merl-verify {N}`
- Schema scripts to run on dev before deploy; anything left undone, said plainly
- Next: `/merl-review-pr {N}`

## Raise these, don't decide them alone

Message providers and templates; the first administrator; role-permission matrices; new storage;
anything that changes a contract's routes or payloads beyond the spec; anything the brief lists under
*Raise these*.

## Red flags: stop and correct

| Thought | Reality |
|---|---|
| "The test is obvious, I'll write it after" | Write it first and watch it fail; that's how you know it tests the change |
| "I'll update the contract/Postman in another PR" | Clients read the contract; the PR isn't done without it |
| "This query works, Mockito proves it" | Mockito never runs JPQL. List it as unverified |
| "Just log the phone number to debug" | Ids and codes only. Never contacts |
| "Quick fix in the controller" | Rules live in services, or the other channel skips them |
| "One small refactor while I'm here" | Raise it; keep the diff to the spec |

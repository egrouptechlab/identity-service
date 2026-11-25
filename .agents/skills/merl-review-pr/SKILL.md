---
name: merl-review-pr
description: Use when reviewing a pull request or branch on the CREAW MERL backend, whether a self-review of your own PR before marking it ready or a peer review of a teammate's, or when asked to check a MERL change for bugs, security, privacy or contract problems.
argument-hint: "<PR-number | issue-number | branch>"
effort: high
---

# Review a MERL pull request

Review a change the way a principal Spring engineer, a CREAW safeguarding-minded domain expert and a
lead QA would, using `references/checklist.md`. Scope: correctness, security and privacy, contract and
client safety, conventions, tests, and whether the code does what the spec says.
**REQUIRED BACKGROUND:** merl-platform.

> **GitHub account rule:** before any `gh` call, run the identity check in merl-platform → GitHub;
> it must print `egrouptechlab`, otherwise stop. Every `gh` command carries the `egrouptechlab`
> token, as written below. Never a bare `gh`, never `gh auth switch`, never another account.

## Step 0: Find the PR and the mode

Every `gh` command in this skill runs as `egrouptechlab`: prefix it with
`GH_TOKEN=$(gh auth token --user egrouptechlab)` (merl-platform → GitHub).

1. Resolve the target:
   - a PR number → `GH_TOKEN=$(gh auth token --user egrouptechlab) gh pr view {n} --json number,title,headRefName,baseRefName,isDraft,author,url,body`;
   - an issue number → `GH_TOKEN=$(gh auth token --user egrouptechlab) gh pr list --search "{N} in:body" --state open` and the branch
     `feature/{N}-*` / `fix/{N}-*`;
   - a branch with no PR → review `git diff origin/development...<branch>`; post nothing.
2. Spec: `docs/analysis/issue-{N}.md` on the PR branch, if there is one. No spec → Step 3b reviews
   against the issue's acceptance criteria instead and says so.
3. **Ask the mode** (authorship decides, not draft status):
   - **Self-review:** fix mechanical findings test-first; ask before anything risky.
   - **Peer review:** report every finding; change nothing.

## Step 1: Get the change

```bash
git fetch origin
GH_TOKEN=$(gh auth token --user egrouptechlab) gh pr diff {n}              # or git diff origin/development...HEAD
GH_TOKEN=$(gh auth token --user egrouptechlab) gh pr view {n} --comments   # earlier review rounds
```

Read every changed file in full where the diff alone hides context (the whole service, not three
lines of it).

## Step 2: Load the checklist

Read `references/checklist.md`. If it can't be read, stop: a review without it isn't this review.

## Step 3: Review in two passes, three lenses

- **Pass 1, CRITICAL:** safety and privacy, authorization, audit, transactions, data and schema,
  client contracts, idempotency, module boundaries.
- **Pass 2, INFORMATIONAL:** conventions, logging, performance, readability, tests, docs.

Apply each lens across both passes:

| Lens | Asks |
|---|---|
| Principal Spring engineer | Will this behave under concurrency, failures and real data? Is it the simplest code that meets the rule? |
| CREAW domain and safeguarding | Who can now see or do what? Could a survivor, a shared phone or a donor figure be hurt by this? |
| Lead QA | Which rule has no test? Which test would pass even if the code were wrong? What does the suite not prove? |

Every finding: severity, `path:line`, what's wrong, a concrete failure scenario, and the fix.
Something real but outside the checklist goes under "Lens observations".

## Step 3b: Traceability (mechanical)

Build the table in the report from the spec:

- each **Business Rule** (R1…) → the test that asserts it (name the method). No test → CRITICAL.
- each **route** → `RoutePermissionManager` rule and its `RoutePermissionManagerTest` case, contract section, Postman request.
  Any missing → finding.
- each **Ripple** row marked affected → the change is in the diff. Missing → finding.
- each schema change → `creaw.sql` **and** a `docs/sql/` script, matching the entity.

## Step 4: Fix first (self-review only)

| Finding | Action |
|---|---|
| Mechanical, local, behaviour-preserving (a missing `@Auditable`, a log line with a phone number, a missing Postman request, an unmasked field, a missing test for a stated rule) | Fix it: test first where behaviour is involved |
| Changes behaviour, a contract, the schema, permissions, or more than one module | Ask, one question per finding, with your recommendation |
| User declines a **CRITICAL** fix | Record it under Deferred; result becomes `ISSUES DEFERRED` |
| User declines an INFORMATIONAL fix | Record it under Skipped; result unaffected |

Peer review: fix nothing; every finding goes under Suggested.

## Step 5: Green after fixes

`./gradlew build` after the last fix. A failure you caused gets fixed; never weaken a test. Commit the
fixes (self-review) as small commits describing the behaviour, after asking once.

## Step 6: Report and post

1. Write the report from `references/report-template.md` to the scratchpad.
2. **Result** (first line of every posted comment, exactly):
   `[merl-review-pr] Result: CLEAN | ISSUES FIXED | ISSUES DEFERRED | BLOCKED`
   - `CLEAN`: no findings. `ISSUES FIXED`: all CRITICAL fixed (peer: none found). `ISSUES DEFERRED`:
     a CRITICAL remains (peer review with any CRITICAL is this). `BLOCKED`: couldn't complete.
3. **Ask once before posting** (visible to the team), then:
   - PR: `GH_TOKEN=$(gh auth token --user egrouptechlab) gh pr comment {n} --body-file <scratchpad>/review-summary.md` (result line, counts, top
     findings, link to the issue comment);
   - issue: `GH_TOKEN=$(gh auth token --user egrouptechlab) gh issue comment {N} --body-file <scratchpad>/review.md` (full report).
   Peer review may use `GH_TOKEN=$(gh auth token --user egrouptechlab) gh pr review {n} --comment --body-file …` instead.
4. Never include real people's data, secrets or tokens in a comment.

## Step 7: Summary

Result, findings by severity (fixed / asked / deferred / suggested), the traceability gaps, what the
suite doesn't prove, and the next step: `/merl-verify {N}`.

## Rules

- A CRITICAL finding needs a failure scenario someone could reproduce; otherwise it's INFORMATIONAL.
- Don't flag what the suppressions list in the checklist excludes.
- Self-review never changes a contract, schema or permission without the user's explicit yes.
- Posted comments start with the exact result line; `merl-sdlc` reads it.

---
name: psp-review-pr
description: Use when reviewing a pull request or branch on the merchant onboarding backend, whether a self-review before marking it ready or a peer review of a teammate's, or when asked to check a backend change for bugs, money-handling, permission, data-exposure, schema or contract problems.
argument-hint: "<PR-number | issue-number | branch>"
effort: high
---

# Review an onboarding backend pull request

Review a change the way a principal backend engineer and a payments operations expert would, using
`references/checklist.md`. Scope: correctness, money and data safety, permissions, schema and
contract fidelity, transactions, conventions, tests, and whether the code does what the spec says.
**REQUIRED BACKGROUND:** psp-platform (and its `references/api-conventions.md`).

> **GitHub account rule:** resolve `REPO` and `OWNER` and run the identity check in psp-platform →
> GitHub before any `gh` call. Every `gh` command carries `GH_TOKEN=$(gh auth token --user "$OWNER")`
> and `--repo "$REPO"`. Never a bare `gh`, never `gh auth switch`.

## Step 0: Find the PR and the mode

1. Resolve the target: a PR number → `gh pr view {n} --json
   number,title,headRefName,baseRefName,isDraft,author,url,body`; an issue number →
   `gh pr list --search "{N} in:body" --state open` and the branch `feature/{N}-*` / `fix/{N}-*`; a
   branch with no PR → review `git diff origin/development...<branch>` and post nothing.
2. Spec: `docs/analysis/issue-{N}.md` on the branch. None → review against the issue's acceptance
   criteria and the spec features it names, and say so.
3. **Ask the mode** (authorship decides): **self-review** (fix mechanical findings test-first; ask
   before anything risky) or **peer review** (report only; change nothing).

## Step 1: Get the change

```bash
git fetch origin
GH_TOKEN=… gh pr diff {n} --repo "$REPO"       # or git diff origin/development...HEAD
GH_TOKEN=… gh pr view {n} --comments --repo "$REPO"
```

Read every changed file in full where the diff hides context (the whole service method and its
controller, not three lines). Read the spec features it implements and the schema tables it
touches.

## Step 2: Load the checklist

Read `references/checklist.md`. If it can't be read, stop: a review without it isn't this review.

## Step 3: Two passes, two lenses

- **Pass 1, CRITICAL:** money, permissions and separation of duties, protected data, writes
  (transaction boundaries, version checks where two writes clash), schema and contract fidelity.
- **Pass 2, INFORMATIONAL:** conventions, module boundaries, performance, tests, docs.

| Lens | Asks |
|---|---|
| Principal backend engineer | Will it behave under a concurrent edit, a retried request, a constraint violation? Is it the simplest code that meets the rule? Does the audit row land in the same transaction as the write? |
| Payments operations | Could a KYB decision or a feature change happen twice, without the right approver, or leave a merchant's effective status wrong? Does every error code tell the caller the truth? |

Every finding: severity, `path:line`, what's wrong, a concrete failure scenario, the fix. Real
issues outside the checklist go under "Lens observations".

## Step 3b: Traceability (mechanical)

From the spec:
- each **Business Rule** → the test asserting it (file and test name). None → CRITICAL for rules
  about money, permissions or data exposure; INFORMATIONAL otherwise.
- each **route** → matches the spec's JSON example exactly (field names, status/error codes).
- each **schema dependency** → the column/table exists in `identity.sql`, or a migration is in the
  diff.
- each **Ripple** row marked affected → the change is in the diff.

## Step 4: Fix first (self-review only)

| Finding | Action |
|---|---|
| Mechanical, local, behaviour-preserving (a missing `@PreAuthorize`, an unmasked field in a DTO, an `AuditLog` row saved directly instead of through `AuditWriter`, a missing test for a stated rule) | Fix it, test first where behaviour is involved |
| Changes behaviour, the spec's contract, a schema migration, or shared infrastructure | Ask, one question per finding, with your recommendation |
| User declines a CRITICAL fix | Record under Deferred → result `ISSUES DEFERRED` |
| User declines an INFORMATIONAL fix | Record under Skipped |

Peer review: fix nothing; everything goes under Suggested.

## Step 5: Green after fixes

`./gradlew --no-daemon test`. Fix what you broke; never weaken a test. Commit fixes (self-review)
as small behaviour-describing commits, after asking once.

## Step 6: Report and post

1. Write the report from `references/report-template.md` to the scratchpad.
2. First line of every posted comment, exactly:
   `[psp-review-pr] Result: CLEAN | ISSUES FIXED | ISSUES DEFERRED | BLOCKED`
   (`ISSUES DEFERRED`: a CRITICAL remains; a peer review with any CRITICAL is this.)
3. **Ask once before posting**, then the summary on the PR (`gh pr comment {n} --body-file …`) and
   the full report on the issue (`gh issue comment {N} --body-file …`), both with the prefix. Peer
   review may use `gh pr review {n} --comment --body-file …`.
4. No real merchant or customer data, secrets or tokens in a comment.

## Step 7: Summary

Result, findings by severity (fixed / asked / deferred / suggested), traceability gaps, what the
suite doesn't prove, next: `/psp-verify {N}`.

## Rules

- A CRITICAL finding needs a failure scenario someone could reproduce; otherwise it's INFORMATIONAL.
- Don't flag what the checklist's suppressions exclude.
- Self-review never changes the spec's contract, a migration, or shared infrastructure without an
  explicit yes.
- Posted comments start with the exact result line; `psp-sdlc` reads it.

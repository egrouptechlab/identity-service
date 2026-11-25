---
name: psp-implement
description: Use when implementing, continuing or finishing work on the merchant onboarding backend, either a GitHub issue that has a spec (docs/analysis/issue-{N}.md) or a whole area from a module brief (00-foundation, 01-onboarding), including "build" or "execute" a spec feature like ONB-05.
argument-hint: "<issue-number | module brief, e.g. 01-onboarding | feature id, e.g. ONB-05>"
effort: xhigh
---

# Implement an onboarding backend change (tests first → draft PR)

Turn an approved spec or module brief into working routes: failing tests first, then the code, then
a green gate, then a draft PR into `development`. You are the principal backend engineer and the
payments domain expert at once: say so when a choice could double-write money data, let a maker
approve their own work, return an unmasked secret, compute a value another service owns, or leave
the audit trail incomplete.
**REQUIRED BACKGROUND:** psp-platform. Read `references/architecture.md`,
`references/api-conventions.md` and `references/testing.md` before writing code; `references/
schema.md`, `references/sql-templates.md` and `references/onboarding-checklist.md` for the feature's
routes.

> **GitHub account rule:** resolve `REPO` and `OWNER` and run the identity check in psp-platform →
> GitHub before any `gh` call. Every `gh` command carries `GH_TOKEN=$(gh auth token --user "$OWNER")`
> and `--repo "$REPO"`. Never a bare `gh`, never `gh auth switch`.

## Step 0: What to build

| Argument | Source of the work |
|---|---|
| An issue number | `docs/analysis/issue-{N}.md` on `feature/{N}-*` (or `fix/{N}-*`) |
| A brief name | `modules/<NN>-<name>.md` next to this file |
| A feature id (`ONB-05`) | Its brief's section plus the spec's feature section; confirm scope with the user first |

- Issue with no spec → stop: "No spec for #N. Run `/psp-analyze-issue N` first."
- Spec says `IMPLEMENTED` → ask whether to continue on the existing branch.
- **`00-foundation` not done** (no shared envelope/exception-handler/idempotency infrastructure
  exists under `com.stride.onboarding` yet — the package/app/db rename itself, part 1, is already
  done) and the work is an ONB feature → stop and offer to do the needed foundation part first.
- A column or table the feature needs isn't in `identity.sql` (`references/schema.md` → Open
  questions) → draft the Flyway migration and get it confirmed before coding against it.

## Step 1: Get on the branch

```bash
git fetch origin
git switch feature/{N}-…            # or: git switch -c feature/<brief> origin/development
git pull --ff-only                   # if it has an upstream
git log --oneline origin/development..HEAD
```

Never work on `development` or `main`. If `origin/development` moved on, ask before merging it in.
Resuming: read the spec, `git log` and the PR to see what's done; continue from the first
unfinished step.

## Step 2: Plan in the conversation

From the spec or brief and the code you'll touch:

- entities/repositories/services/controllers to add or change; which module/package they land in
  (`references/architecture.md`);
- the migration this needs, if any, and its exact columns;
- the test that proves each rule (R1, R2 …) from `references/onboarding-checklist.md` and each
  permission;
- anything the spec leaves open.

Ask about real gaps before coding, quoting the spec. Don't ask what the sources settle.

## Step 3: Tests first (red)

1. **Service-layer rules:** each row of `references/onboarding-checklist.md` this route touches —
   duplicate checks, maker-checker, KYB blockers, feature gating — as a Mockito-backed unit test
   against a mocked repository.
2. **Controller-slice tests:** permission refusal (403 before any service call), input validation
   (422 `VALIDATION` with the dotted field path, 422 `UNKNOWN_FIELD` for an extra key), the
   envelope shape, following the existing `@WebMvcTest` + `@MockitoBean` + slice-test-base pattern
   (`references/testing.md`).
3. **Schema-dependent rules** (a unique constraint, a check constraint) that can't be proven
   without a real database: name them as not provable by this suite, don't skip them silently.
4. Run them: `./gradlew test --tests "*.ClassName"`. **Each must fail for the reason the change
   fixes.** Show the failure summary.

## Step 4: Code (green), in working steps

In this order, running the relevant tests after each:

1. **Migration** (if needed): the Flyway script in `db/migration`, confirmed with the user.
2. **Entity/DTO:** JPA entity matching `identity.sql` exactly (column names, nullability); request
   and response DTOs matching the spec's JSON example exactly (field names, types, optionality).
3. **Repository:** Spring Data JPA, excluding `is_deleted = 1` at the query, never after.
4. **Service:** the rule logic and `@Auditable` where it writes. No idempotency or version check
   (`psp-platform` rule 5); lock the row (`lockActiveById`) only where two writes could clash.
5. **Controller:** `@PreAuthorize` with the exact permission code, `@Valid` on the request DTO,
   mapping to the response DTO.
6. **Spec:** update `docs/Merchant Onboarding API — Backend Spec.md` in the same change if the
   route's shape differs from what's written there — the spec is the only contract, there's no
   separate document to catch the drift later.

Keep the diff to the spec. No drive-by refactors or MERL clean-ups; raise them instead.

## Step 5: Look at it

Start the app (`./gradlew bootRun`) and call the new/changed routes with `curl` or the Postman
collection (`docs/api-testing/postman`, if restored) as each relevant role: one with the
permission, one without, and the maker for a KYB/approval route. Check the envelope and status
codes. This is a sanity
pass; `psp-verify` is the proof.

## Step 6: Move the artefacts with the code

From the spec's Ripple table, in the same branch: the spec document itself, `references/schema.md`
and `onboarding-checklist.md` if the schema or rules changed, README/env vars, the migration.

## Step 7: Green gate

```bash
./gradlew --no-daemon test
```

Fix every failure; never weaken, skip or delete a test. A failure already on `development` and
unrelated → show it and ask.

Then read your own diff (`git diff origin/development...HEAD`) once for: a route without its
permission check, a money field held as `double`/`float`, a computed value another service owns, an
unmasked field in a response DTO, an idempotency key or `updated_at` check added back, a
hand-rolled audit insert instead of `@Auditable`, a MERL class imported from new code, dead code.

## Step 8: Commit, push, draft PR

1. **Ask before the first commit** of this run; one approval covers this run's commits. Small
   commits, imperative sentences describing behaviour ("Refuse KYB approval while a document is
   UPLOADED"). Stage explicit paths; never `git add -A`.
2. **Never mention Claude or Anthropic** in commits, PR titles or bodies.
3. Update the spec's status line to `**Status:** IMPLEMENTED — PR #<n>` once the PR exists; commit
   it.
4. **Ask before pushing and opening the PR**, then:
   ```bash
   git push -u origin HEAD
   GH_TOKEN=$(gh auth token --user "$OWNER") gh pr create --repo "$REPO" \
     --draft --base development --title "<what changes>" --body-file <scratchpad>/pr.md
   ```
   Body from `pr-template.md` in this directory.

## Step 9: Report

What was built; each rule and permission with its test; decisions and why; open questions; gate
output (one line on success, real output on failure); **not proven by the suite** (a real MySQL
constraint, a live portal call) → `/psp-verify {N}`; any migration still unapplied; next:
`/psp-review-pr {N}`.

## Raise these, don't decide them alone

Which role holds a permission; a new status value the spec doesn't list; computing anything a
different service owns; returning any unmasked or decrypted value; a route beyond the spec; a
schema migration beyond what the issue names; anything the brief lists under *Raise these*.

## Red flags: stop and correct

| Thought | Reality |
|---|---|
| "I'll add the audit insert myself here" | Use `@Auditable`/`AuditAspect`; a hand-rolled insert in the wrong transaction writes the row for a failed call |
| "`double amount` is fine, it's just a sum" | Money is `BigDecimal`/decimal string end to end; a `double` loses cents silently |
| "I'll compute the fee here for now" | The collection/payout service computes it; this service shows what it returns |
| "The column doesn't exist, I'll store it in `status_description`" | That's a migration to propose, not a column to repurpose |
| "Check-then-insert is fine, it's a rare race" | Rely on the unique constraint and catch the violation, or wrap both in one transaction |
| "Test after, it's just a backend rule" | Write it first and watch it fail |

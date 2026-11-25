---
name: psp-analyze-issue
description: Use when a GitHub issue for the merchant onboarding backend needs a technical spec before coding, when grooming or estimating an issue, or when asked to analyse an issue by number or URL.
argument-hint: "<issue-number-or-URL> [--force]"
effort: high
---

# Analyse an onboarding backend issue into a spec

Turn a GitHub issue into a spec good enough that implementation, review and verification need
nothing else: the routes and their contract, the entities/tables involved, the rules and the tests.
You are the principal backend engineer and the payments domain expert at once. Interactive: ask
when a fact is missing; never guess a rule, a permission, a column or a file path.
**REQUIRED BACKGROUND:** psp-platform (read `references/architecture.md`, `references/schema.md`,
`references/api-conventions.md` and `references/onboarding-checklist.md` before designing).

> **GitHub account rule:** resolve `REPO` and `OWNER` and run the identity check in psp-platform →
> GitHub before any `gh` call. Every `gh` command carries `GH_TOKEN=$(gh auth token --user "$OWNER")`
> and `--repo "$REPO"`. Never a bare `gh`, never `gh auth switch`.

**The spec** is `docs/analysis/issue-{N}.md`, committed on the issue's branch. `psp-implement`,
`psp-review-pr`, `psp-verify` and `psp-sdlc` all read it.

## Step 0: Input and existing work (no network yet)

1. Accept `123`, `#123` or an issue URL; take `N`. Note `--force`.
2. `git fetch origin --quiet`; `git branch -a --list "*/{N}-*"` (glob, so `#12` doesn't match `#123`;
   strip `remotes/origin/`, dedupe). A branch with `docs/analysis/issue-{N}.md` and no `--force` →
   stop:
   > The spec for #N already exists on `<branch>`. Re-run with `--force` to redo it, or edit it there.

## Step 1: Fetch the issue

```bash
GH_TOKEN=$(gh auth token --user "$OWNER") gh issue view {N} --repo "$REPO" \
  --json number,title,body,labels,state,comments,url
```

Access error → stop and ask for `! gh auth login`. Not found → say so. Closed → ask whether to
continue. Thin issue → offer to improve it with `psp-log-issue`'s template, or carry the gaps into
Step 4.

## Step 2: Current behaviour, from the code and schema

1. Read the spec sections the issue names, end to end, including the Conventions section and any
   business rules that apply. Read `identity.sql` for the tables behind them (columns, enums,
   unique keys, checks) — `references/schema.md` is the quick version, `identity.sql` is authoritative.
2. Find the code: is there already a controller/service/repository/entity for this route? Most of
   `src/main/java` is still MERL legacy — say so plainly if nothing onboarding-specific exists for
   this area yet, rather than describing MERL code as if it were relevant.
3. Describe current behaviour **only from what you read**, citing `path:line` for code or the
   spec/schema section for everything else. A bug needs the spec line and the code line (or the
   schema's absence of a column) that disagree.

## Step 3: Design

The simplest design that fits the schema and the conventions. Decide and record:

- **Placement:** module/package under `com.stride.onboarding` (per `references/architecture.md`'s
  tiered-module pattern); entity, repository, service, controller classes to add or change.
- **Routes:** each — method, path, permission code, request fields (type, required, format rule
  from the spec, e.g. `^[A-Z][A-Z0-9]{2,7}$`), response shape (exact JSON keys, matching the
  spec's example), status and error codes. Mark each **exists in the spec** (cite the section) or
  **new** (needs the spec updated in the same change — this repo's spec is the only contract, there
  is no separate BFF-contract document to update).
- **Schema:** does every column/table the design needs already exist in `identity.sql`? If not,
  write the migration (file name, columns, types, constraints) and flag it for confirmation —
  never design around a missing column silently.
- **Rules:** each as one testable sentence, citing the spec's rule text, with the layer that
  enforces it (controller validation, service rule, repository constraint). A rule only the schema
  enforces (a unique key, a check constraint) is listed as "schema" and gets a note on what error
  code that becomes at the API layer.
- **Ripple:** every row of `ripple-map.md`, affected or not, with why.

## Step 4: Clarify

Collect every open point, then one `AskUserQuestion` round (up to 4 questions; a numbered list in
one question when there are more). Each: the passage it comes from, the question, and a
recommended answer with its reason. Afterwards restate the answers in one "Here's what I'll use"
block.

**Work this checklist in full. Each item is answered in the spec or marked "N/A because …":**

1. **Who:** the `psp.*` code for each route; whether a maker-checker rule applies.
2. **Separation of duties:** KYB creator ≠ approver, or any other four-eyes rule; how the refusal
   reads (code and message).
3. **Money:** amounts as decimal strings end to end; whole-unit validation; fees/limits only from
   the owning service, never computed here.
4. **Protected data:** only masked values leave the service where the spec says so; no
   `*_hash`/`*_enc`/secrets outside the one-time display; phone lookups in a request body, not a
   query string.
5. **Writes:** required reasons, audit action name (no idempotency key or `updated_at` check —
   `psp-platform` rule 5),
   from `references/domain.md`'s catalogue.
6. **Cross-service timing:** what this route returns before another service has synced
   (`synced: false`, `SERVICE_NOT_SYNCED`) and how a caller is expected to poll or retry.
7. **Lists:** paging, filters on indexed columns, `totals` as a separate query, newest-first default.
8. **Schema:** which columns/tables exist today vs. need a migration (`references/schema.md`).
9. **Contract:** does the route's shape match the spec's JSON example exactly (key names, casing,
   nesting)?

**Ask** whenever a cell would otherwise need "probably", "TBD" or "likely". Assume only cosmetic
choices with an obvious convention, and list them under Open questions as assumed.

## Step 5: Draft the spec

Fill `spec-template.md` from this directory. **Its headings are a fixed contract** four skills
search by exact text: fill them, never rename, reorder or drop one. Cite real paths. Describe
tests; don't write them. Show the full draft and loop on edits until the user confirms the content.

## Step 6: Branch, save, commit

1. `git fetch origin && git switch -c feature/{N}-{slug} origin/development` (`fix/{N}-…` for a
   bug; with `--force` on an existing branch, switch to it).
2. Write `docs/analysis/issue-{N}.md`.
3. **Ask before committing** (content approval isn't commit approval):
   > Commit the spec on `feature/{N}-…` (not pushed)?
   Yes → `git add docs/analysis/issue-{N}.md && git commit -m "Add the analysis spec for #{N}"`.

## Step 7: Optional issue comment

Ask once: "Post a short comment on #N with the design summary and open questions?" Only on yes,
`gh issue comment {N} --body-file <scratchpad>/comment.md` with the prefix. No real data.

## Step 8: Summary

Issue, branch, spec saved and committed (sha) or not, decisions and answers, **unresolved decisions
that may bite later**, any migration still to be written and confirmed, and next:
`/psp-implement {N}`.

## Rules

- Every claim in Current Behaviour and Design points at a real file, spec section or schema table.
- The checklist is a floor; an item left unconsidered is a defect.
- Ripple has a row for every item in `ripple-map.md`.
- Specs carry no real merchant or customer data.

---
name: merl-analyze-issue
description: Use when a GitHub issue for the CREAW MERL backend needs a technical spec or design before coding, when grooming or estimating an issue, or when asked to analyse an issue by number or URL.
argument-hint: "<issue-number-or-URL> [--force]"
effort: high
---

# Analyse a MERL issue into a spec

Turn a GitHub issue into a spec good enough that implementation, review and verification need nothing
else. Interactive: ask when a fact is missing; never guess a rule, a permission or a file path.
**REQUIRED BACKGROUND:** merl-platform (read its `references/conventions.md` and
`references/ripple-map.md` before designing).

> **GitHub account rule:** before any `gh` call, run the identity check in merl-platform → GitHub;
> it must print `egrouptechlab`, otherwise stop. Every `gh` command carries the `egrouptechlab`
> token, as written below. Never a bare `gh`, never `gh auth switch`, never another account.

**The spec** is `docs/analysis/issue-{N}.md`, committed on the issue's branch. `merl-implement`,
`merl-review-pr`, `merl-verify` and `merl-sdlc` all read it.

## Step 0: Input and existing work (no network yet)

1. Accept `123`, `#123` or an issue URL; take the number `N`. Note `--force`.
2. Look for earlier work: `git fetch origin --quiet` then
   `git branch -a --list "*/{N}-*"` (glob, so `#12` doesn't match `#123`; strip `remotes/origin/`
   and dedupe). If a branch has `docs/analysis/issue-{N}.md` and `--force` wasn't given, stop:
   > The spec for #N already exists on `<branch>`. Re-run with `--force` to redo it, or edit it there.

## Step 1: Fetch the issue

Every `gh` command in this skill runs as `egrouptechlab` (merl-platform → GitHub):

```bash
GH_TOKEN=$(gh auth token --user egrouptechlab) gh issue view {N} --repo egrouptechlab/creaw-merl-backend-service \
  --json number,title,body,labels,state,comments,url
```

- Access error → stop and ask the user to run `! gh auth login` as `egrouptechlab`.
- Not found → say so; don't analyse from memory.
- Closed → ask whether to continue.
- Thin issue (no acceptance criteria, no "why") → offer to improve it first with `merl-log-issue`'s
  template, or carry the gaps into Step 4's questions.

## Step 2: Current behaviour, from the code

1. Read the contract sections, plan module and `creaw.sql` tables the issue touches.
2. Find the classes involved: controller → service → repository → entity, the mapper and DTOs, the
   `RoutePermissionManager` rule, existing tests.
3. Describe current behaviour **only from what you just read**, citing `path:line`. A bug needs the
   contract line and the code line that disagree.

## Step 3: Design

Pick the simplest design that fits the existing conventions. Decide and record:

- **Placement:** which module owns it (one owner per table; tier rules). A new module needs a tier.
- **Routes and payloads:** exact paths, methods, fields, casing, status codes, `errorCode`s, in
  contract style. Additive where clients already depend on the shape.
- **Data:** columns, tables, indexes, seeds; enum vs table vs config list; the `docs/sql/` script
  and the `creaw.sql` change; what happens to existing rows.
- **Permissions:** the code for each route, pillar narrowing, 403 vs 404, safeguards.
- **Audit and logging:** which writes, `@Auditable` payload (stored in full; never credentials), log lines.
- **Rules:** each business rule as one testable sentence, in the service that owns it.
- **Ripple:** every row of `ripple-map.md`, affected or not, with why.

## Step 4: Clarify

Collect every open point from Steps 1–3, then ask in one `AskUserQuestion` round (up to 4 questions,
or a numbered list in one question when there are more). Each question: the passage it comes from,
the question in plain words, and a recommended answer with its reason. After answers, restate them in
one "Here's what I'll use" block before drafting.

**Work this checklist in full. Each item is answered in the spec or marked "N/A because …":**

1. **Who may do it:** permission code per route; which pillars; what a caller without it gets.
2. **VAWG and privacy:** can the change show survivor status, contacts or ID numbers to someone, in a
   response, log, message, export or channel screen? Masking? Shared phones?
3. **Audit:** every write audited; payload safe to store.
4. **Clients:** does any existing portal, field-app or channels-service caller break? Old field-app
   versions replaying offline items?
5. **Data:** schema change and script; existing rows; soft-deleted and inactive rows; status values.
6. **Idempotency:** replays (`clientId`), double submits, races on unique keys.
7. **Reports:** does any figure in pillar summaries, dashboards or donor reports change meaning?
8. **Validation:** every 422 with its field and message; allowed values listed.
9. **Lifecycle:** allowed state changes; maker-checker; what can't be undone.
10. **Time:** UTC storage vs Africa/Nairobi business periods; date-only fields.

**Ask** whenever a cell would otherwise need "probably", "TBD" or "likely". **Assume** only cosmetic
choices with an obvious convention, and list them under Open questions as assumed.

## Step 5: Draft the spec

Fill `spec-template.md` from this directory. **Its headings are a fixed contract** that four skills
search by exact text: fill them, never rename, reorder or drop one. Cite real paths, classes and
methods. Describe tests; don't write them. Show the full draft in chat and loop on edits until the
user confirms the content.

## Step 6: Branch, save, commit

1. Branch from the latest `development`:
   ```bash
   git fetch origin && git switch -c feature/{N}-{short-slug} origin/development
   ```
   (`fix/{N}-…` for a bug.) With `--force` on an existing branch, switch to it instead.
2. Write `docs/analysis/issue-{N}.md`.
3. **Ask before committing** (content approval isn't commit approval), one yes/no question:
   > Commit the spec on `feature/{N}-…` (not pushed)?
   Yes → `git add docs/analysis/issue-{N}.md && git commit -m "Add the analysis spec for #{N}"`.
   No → leave it written and uncommitted, and say so in the summary.

## Step 7: Optional issue comment

Ask once: "Post a short comment on #N with the design summary and the open questions?" Only on yes:
`GH_TOKEN=$(gh auth token --user egrouptechlab) gh issue comment {N} --body-file <scratchpad>/comment.md`. Never include real people's data.

## Step 8: Summary

- Issue #N fetched; branch `feature/{N}-…`
- Spec saved, committed (sha) or left uncommitted
- Decisions made and questions answered
- **Unresolved decisions that may bite later**, if any were skipped or assumed
- Next: `/merl-implement {N}`

## Rules

- Every claim in Current behaviour and Design points at a real file, class, method or contract
  section. No unattributed claims.
- The checklist is a floor; an item left unconsidered is a defect.
- Ripple has a row for every item in `ripple-map.md`.
- Specs carry no real people's data.
- Design lives in the spec, never in `AGENTS.md` or the README.

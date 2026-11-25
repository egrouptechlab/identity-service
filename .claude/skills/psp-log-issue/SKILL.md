---
name: psp-log-issue
description: Use when someone describes a feature request, bug, change or idea for the merchant onboarding backend in chat and it should become a GitHub issue, or asks to "log", "raise", "file" or "create an issue/ticket" for it.
argument-hint: "[the request, or nothing to use the conversation]"
---

# Log an onboarding backend request as a GitHub issue

Turn a request from chat into one well-formed issue on the repo `origin` points to: clear enough
that `psp-analyze-issue` can design from it without going back to the requester.
**REQUIRED BACKGROUND:** psp-platform.

> **GitHub account rule:** resolve `REPO` and `OWNER` and run the identity check in psp-platform →
> GitHub before any `gh` call. Every `gh` command carries `GH_TOKEN=$(gh auth token --user "$OWNER")`
> and `--repo "$REPO"`. Never a bare `gh`, never `gh auth switch`.

The issue records **what and why**, never how. Design belongs to `psp-analyze-issue`.

## Step 0: GitHub access

Run the identity check. If it fails, stop before drafting: "`gh` has no working login for `$OWNER`.
Run `! gh auth login` and sign in as `$OWNER`, then ask again."

## Step 1: Understand the request

1. Restate it in two sentences: who needs what from this backend, and why.
2. Classify: **feature** (an `ONB-*` route or part of one), **bug** (the spec says X, the code does
   Y), **change** (the spec itself should change), **migration** (a schema gap in
   `references/schema.md` — a missing column or table a route needs), or **chore** (tooling,
   refactor, docs, the MERL-removal migration).
3. **One issue per independent outcome.** A whole spec feature (`ONB-05`) is usually one issue; a
   whole area (all of *Setup and access*) is several. Propose the split and order, and log each.

## Step 2: Ground it (read-only, a few minutes)

- Find the spec feature IDs it touches (`ONB-05`, `X-04` if the cross-cutting conventions apply)
  and quote the rule lines that matter.
- Find where it lands: grep `src/main/java` for an existing controller/service/entity in the same
  area (most of the tree is still MERL legacy — say so if nothing onboarding-specific exists yet).
- Check `references/schema.md` and `references/onboarding-checklist.md` for the exact columns and
  rules involved; check `references/schema.md` → Open questions for a schema gap the request runs
  into.
- For a bug: the spec line it breaks and the code that breaks it, with steps to reproduce
  (`./gradlew bootRun`, then the request that fails).
- Duplicates: `GH_TOKEN=… gh issue list --repo "$REPO" --state all --search "<words>" --limit 10`.
  If one matches, show it and ask whether to comment there instead.
- Fill **affected** from `psp-platform/references/ripple-map.md`: the portal frontend, the
  collection/payout services, `identity.sql`/a migration.

## Step 3: Ask what's missing

One `AskUserQuestion` (up to 4 questions), each with a recommended answer: which role(s) use it,
the outcome that counts as done, what's explicitly out, and any money, permission or
data-exposure concern. Skip what the request or spec already settles. "Use your judgement" →
record the assumption under Open questions.

Always raise, never assume: anything that **changes a permission check**, **touches money fields**
(amounts, fees, limits), **exposes previously masked data**, or **needs a schema migration**.

## Step 4: Draft

Fill `issue-template.md` from this directory:

- Acceptance criteria are observable (Given / When / Then), including who must **not** be able to
  do it (a caller without the permission code, the merchant's own creator for a KYB decision).
- Cite spec feature IDs and real paths found in Step 2; mark guesses as guesses.
- **No real data.** No real merchant names, phone numbers, registration numbers, KRA PINs or
  document contents. Invented examples only (`ACME`, `KES 12,500`, `PVT-2019-001234`).
- Title: imperative, specific, under 70 characters ("Refuse KYB approval while a document is
  UPLOADED").

Show the draft and ask: "Anything to change before I create it?" Loop until confirmed.

## Step 5: Labels and create

Map the type to a default label (feature/change → `enhancement`, bug → `bug`, migration →
`enhancement` plus a note it needs a schema change, chore → `documentation`/none); check
`gh label list`; ask before creating any. Create only after Step 4's confirmation, body from a
scratchpad file:

```bash
GH_TOKEN=$(gh auth token --user "$OWNER") gh issue create --repo "$REPO" \
  --title "<title>" --body-file <scratchpad>/issue.md --label "<labels>"
```

## Step 6: Report

Issue URL and number, labels, split-off issues still to log, and next: `/psp-analyze-issue <number>`
(or `/psp-sdlc <number>`).

## Common mistakes

| Mistake | Instead |
|---|---|
| Entity/repository/DTO shapes in the issue | The outcome; design is analysis |
| "Build ONB-07 to 10" as one issue | One route or rule-group per issue |
| "Works correctly", "handles it properly" | Given / When / Then a reviewer can check against the response |
| A real merchant as the example | Invented data |
| Creating before the user saw the draft | Draft → confirm → create |

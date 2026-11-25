---
name: merl-log-issue
description: Use when someone describes a feature request, bug, change or idea for the CREAW MERL backend in chat and it should become a GitHub issue, or asks to "log", "raise", "file" or "create an issue/ticket" for it.
argument-hint: "[the request, or nothing to use the conversation]"
---

# Log a MERL request as a GitHub issue

Turn a request from chat into one well-formed issue on `egrouptechlab/creaw-merl-backend-service`:
clear enough that `merl-analyze-issue` can design from it without going back to the requester.
**REQUIRED BACKGROUND:** merl-platform.

> **GitHub account rule:** before any `gh` call, run the identity check in merl-platform → GitHub;
> it must print `egrouptechlab`, otherwise stop. Every `gh` command carries the `egrouptechlab`
> token, as written below. Never a bare `gh`, never `gh auth switch`, never another account.

The issue records **what and why**, never how. Design belongs to `merl-analyze-issue`.

## Step 0: GitHub access

Every `gh` command in this skill runs as `egrouptechlab` (merl-platform → GitHub). Check access:

```bash
GH_TOKEN=$(gh auth token --user egrouptechlab) gh repo view egrouptechlab/creaw-merl-backend-service --json name -q .name
```

If it fails, stop before any drafting and say: "`gh` has no working `egrouptechlab` login. Run
`! gh auth login` and sign in as `egrouptechlab`, then ask again."

## Step 1: Understand the request

1. Restate the request in two sentences: who needs what, and why.
2. Classify: **feature**, **bug** (something the contract says that the code doesn't do), **change**
   (the contract itself should change), or **chore** (docs, tooling, refactor).
3. **One issue per independent outcome.** If the request holds several that could ship separately,
   propose the split and an order, and log each through this skill.

## Step 2: Ground it (read-only)

Spend a few minutes, not an analysis:

- Find where it lands: grep the contracts, the plan and `src/main/java` for the routes, tables and
  modules it touches. Name them; don't design.
- For a bug, find the contract line it breaks and the code that breaks it.
- Duplicates: `GH_TOKEN=$(gh auth token --user egrouptechlab) gh issue list --state all --search "<key words>" --limit 10`. If one matches, show it
  and ask whether to comment there instead.
- Fill the **affected clients** line from `merl-platform/references/ripple-map.md`: portal, field
  app, channels service, reports.

## Step 3: Ask what's missing

Ask only what changes the issue, all at once in one `AskUserQuestion` (up to 4 questions), each with a
recommended answer: who uses it, the outcome that counts as done, what's explicitly out, and any
safety concern. Skip anything the request or the docs already settle. If they say "use your
judgement", record the assumption in the issue's **Open questions**.

Always raise, never assume: anything that touches **VAWG data**, what a **shared phone** could show,
**who can see** a record (permissions), or **a reporting figure** donors receive.

## Step 4: Draft

Fill `issue-template.md` from this directory. Rules:

- Acceptance criteria are observable behaviour (Given / When / Then), each one testable.
- Name real routes, tables and modules where Step 2 found them. Mark guesses as guesses.
- **No real people's data.** GitHub is outside MERL: no names, phone or ID numbers, CREAW ids,
  case details or screenshots of records. Use made-up examples.
- Title: imperative and specific, under 70 characters ("Let WEE officers filter grants by county").

Show the full draft in chat and ask: "Anything to change before I create it?" Loop until confirmed.

## Step 5: Labels and create

1. Labels: map the type to an existing label (feature or change → `enhancement`, bug → `bug`,
   docs chore → `documentation`). Only GitHub's defaults exist; check with `GH_TOKEN=$(gh auth token --user egrouptechlab) gh label list`. Ask
   before creating a new one (for example a pillar label).
2. Creating the issue is visible to the whole team: create it only after the Step 4 confirmation.

```bash
GH_TOKEN=$(gh auth token --user egrouptechlab) gh issue create --repo egrouptechlab/creaw-merl-backend-service \
  --title "<title>" --body-file <scratchpad>/issue.md --label "<labels>"
```

Write the body to a file in the scratchpad directory first; never inline a long body in the command.

## Step 6: Report

Give the issue URL and number, the labels used, any split-off issues still to log, and the next step:
`/merl-analyze-issue <number>` (or `/merl-sdlc <number>` for the whole pipeline).

## Common mistakes

| Mistake | Instead |
|---|---|
| Writing the design (classes, tables, endpoints) into the issue | State the outcome; leave design to analysis |
| One issue holding three unrelated asks | Split, one outcome each |
| Acceptance criteria like "works well", "is fast" | Given / When / Then with a value you could test |
| Real participant details as the example | Invented data |
| Creating the issue before the user saw the draft | Draft → confirm → create |

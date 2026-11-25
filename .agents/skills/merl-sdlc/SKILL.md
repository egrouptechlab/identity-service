---
name: merl-sdlc
description: Runs the full CREAW MERL issue pipeline (log, analyse, implement, review, verify) for one GitHub issue or chat request, detecting finished phases and pausing between phases.
argument-hint: "<issue-number | \"request text\"> [--from log|analyze|implement|review|verify]"
disable-model-invocation: true
model: sonnet
effort: low
---

# MERL pipeline: log → analyse → implement → review → verify

Control flow only. Each phase runs its own skill in full, with all its own questions and gates. This
skill adds: finding where to start, a pause between phases, and looping back when a phase finds a
confirmed problem. The sub-skills set their own model and effort, so routing this one cheaply doesn't
weaken them.

> **GitHub account rule:** before any `gh` call, run the identity check in merl-platform → GitHub;
> it must print `egrouptechlab`, otherwise stop. Every `gh` command carries the `egrouptechlab`
> token, as written below. Never a bare `gh`, never `gh auth switch`, never another account.

| Phase | Skill | Done when |
|---|---|---|
| Log | `merl-log-issue` | An issue number exists |
| Analyse | `merl-analyze-issue` | `docs/analysis/issue-{N}.md` is committed on `feature/{N}-*` / `fix/{N}-*` |
| Implement | `merl-implement` | The spec says `**Status:** IMPLEMENTED — PR #n` and the PR exists |
| Review | `merl-review-pr` | The latest `[merl-review-pr] Result:` comment isn't `BLOCKED` |
| Verify | `merl-verify` | The latest `[merl-verify] Overall result:` comment is neither `BLOCKED` nor `INCONCLUSIVE` |

## Step 0: Where to start

Every `gh` command here runs as `egrouptechlab`: prefix it with
`GH_TOKEN=$(gh auth token --user egrouptechlab)` (merl-platform → GitHub).

`--from <phase>` given → start there, no detection. Otherwise:

1. The argument is text, not a number → start at **Log**.
2. `git fetch origin`; `git branch -a --list "*/{N}-*"` (glob, not grep: `#12` must not match `#123`;
   strip `remotes/origin/`, dedupe). No branch with the spec → **Analyse**.
3. Spec `DRAFT`, or no PR (`GH_TOKEN=$(gh auth token --user egrouptechlab) gh pr list --head <branch> --state all`) → **Implement**.
4. Read PR comments, newest first:
   `GH_TOKEN=$(gh auth token --user egrouptechlab) gh pr view {n} --json comments --jq '.comments | sort_by(.createdAt) | reverse | .[].body'`.
   The first body starting with each marker is that phase's state.
   No review marker, or `BLOCKED` → **Review**.
5. No verify marker, or `BLOCKED`/`INCONCLUSIVE` → **Verify**.
6. All done → say so and ask whether to re-run a phase or stop. Re-runs: Analyse needs `--force`;
   Implement asks to continue on the branch; Review and Verify just post a newer comment.

Presence isn't completion: always read the status line or marker. Never trust memory of an earlier
run; re-check every time.

## Steps 1–5: Run each phase

For each phase from the starting one: invoke its skill with the issue number. When it finishes, show
its summary and ask:

> {Phase} done ({result}). Continue to {next}?

Options: continue / stop here / redo this phase.

- A sub-skill's hard stop (no access, spec exists, isolation gate) → show its message as is and ask:
  fix and retry, skip the phase, or stop. Never bypass it.
- **Review result:**
  - `CLEAN` or `ISSUES FIXED` → on to Verify.
  - `ISSUES DEFERRED` → a CRITICAL finding remains → **loop back**.
  - `BLOCKED` → ask: retry, skip to Verify, or stop.
- **Verify result:**
  - `CLEAN` → finish.
  - `ISSUES FOUND` → **loop back**.
  - `INCONCLUSIVE` → not a pass and not a bug. Ask: re-run Verify with the data or requests that would
    exercise the ABSENT rows, stop as unverified, or loop back if the change seems to have no effect.
  - `BLOCKED` → finish with that result.

## Loop back

> {Phase} found a confirmed problem: {one line}. Go back to `merl-implement` to fix it, then review
> and verify again, or stop here?

Loop back → `merl-implement {N}` (continue on the existing branch), then **always both** Review and
Verify again: a code change makes earlier results stale.

## Finish

Report: the issue, the phases run (skipped as done, looped back), links to the issue, the spec and the
PR, and the overall result:

| Result | Meaning |
|---|---|
| `CLEAN` | Verify observed every signature row; review left no CRITICAL |
| `INCONCLUSIVE` | Verify didn't observe part of the change. Not a pass |
| `ISSUES FOUND` | A confirmed problem remains |
| `BLOCKED` | A phase couldn't complete |
| `STOPPED EARLY AT {phase}` | The user stopped at a pause |

**Only `CLEAN` may offer `GH_TOKEN=$(gh auth token --user egrouptechlab) gh pr ready`.** CI runs only on pushes to `development` and `main`, not on
PRs, so verify's `./gradlew build` is the gate. Then ask once whether to:

1. mark the PR ready: `GH_TOKEN=$(gh auth token --user egrouptechlab) gh pr ready {n}`;
2. post a closing summary on the issue.

Do either only on an explicit yes.

## Rules

- Never skip or bypass a sub-skill's own gates or questions.
- Pause at every phase boundary. Don't run phases in a background agent: the pauses need someone
  present.
- A loop back always re-runs both Review and Verify.
- `INCONCLUSIVE` never counts as done.

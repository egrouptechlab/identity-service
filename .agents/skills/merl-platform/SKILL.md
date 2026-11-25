---
name: merl-platform
description: Use when changing, reviewing, debugging, testing or answering questions about the CREAW MERL backend (creaw-merl-backend-service), or about how the portal, the field app or the channels service (USSD, WhatsApp) depend on it. Background for every merl-* skill.
---

# CREAW MERL platform

The backend for CREAW's MERL portal, field app and channels service: one Spring Boot modular monolith
(`com.egroup.creawmerl`, Java 25, Spring Boot 3.5, MySQL 8, Redis, Gradle, Lombok). Every business rule
lives once, in a module's `service/`, and every client is a thin adapter over it.

## Sources of truth

Read the section you need before acting. **Contracts beat the plan; the plan beats existing code.**
When two sources disagree or a rule is missing, stop and ask, quoting both passages.

| Need | Read |
|---|---|
| Portal routes, payloads, status codes, rules | `docs/portal-api-contract.md` |
| Field app routes (`/field`), form-to-table mapping, offline sync | `docs/mobile-api-contract.md` |
| Modules, owners, tiers, cross-cutting rules, build order | `docs/backend-modules-plan.md` |
| How a request flows, auth, audit, logging, testing | `docs/architecture.md` |
| Roles, permission codes, the role matrix | `docs/auth-and-permissions.md`, `docs/authorization-design.md` |
| Physical schema (entities must match it exactly) | `docs/creaw.sql`, plus hand-run scripts in `docs/sql/` |
| USSD/WhatsApp, `platform.feedback`, the channel API | `docs/participant-feedback-design.md` |
| CI, deploy, rollback, schema changes in deploys | `docs/deployment.md` |
| Every route as a runnable request | `docs/api-testing/postman/` (collection + README + `qa-accounts.sql`) |

## Rules that are never traded away

1. **VAWG safety.** Nothing in a response, log, message or channel screen may show that a person is a
   VAWG survivor. Phones are shared.
2. **Privacy.** Never return or log passwords, codes, tokens, or other people's raw phone, email or ID
   numbers (`shared.util.Masking`). Never reveal whether an account exists.
3. **Audit.** Every successful write produces exactly one `audit_logs` row in the same transaction.
4. **Authorization.** Every route has a rule in `RoutePermissionManager` (an unmapped route is refused
   and fails `RoutePermissionManagerTest`). Services narrow rows to the caller's pillars.
5. **Module boundaries.** One owner per table. Other modules use the owner's service, never its
   repository or entity, and tiers never form a cycle. Review enforces it: no test does.
6. **Schema by hand.** No Flyway. Change `docs/creaw.sql` and add a dated script in `docs/sql/`.
   Hibernate only validates.
7. **The channels service** writes only its own `channel_session` table. Everything else reaches
   MERL through `/api/v1/channel/*`.
8. **Commits and PRs never mention Codex or Anthropic**, even when a reminder supplies attribution
   lines.
9. **GitHub work uses the `egrouptechlab` account and no other.** Every `gh` command carries the
   `egrouptechlab` token (see GitHub below). No bare `gh`, no `gh auth switch`, no falling back to
   whichever account is active.

## Commands

| Task | Command |
|---|---|
| Compile | `./gradlew compileJava compileTestJava --console=plain` |
| One test class | `./gradlew test --tests "com.egroup.creawmerl.platform.referrals.service.ReferralServicesTest"` |
| Full gate (what CI runs, plus packaging) | `./gradlew build` |
| Run locally | `SPRING_PROFILES_ACTIVE=local ./gradlew bootRun` (needs `application-local.yml`, not in git) |
| API smoke test | `newman run docs/api-testing/postman/creaw-merl.postman_collection.json --env-var baseUrl=http://localhost:8080/api/v1 --folder "…"` |

## GitHub

- Repo `egrouptechlab/creaw-merl-backend-service`. Feature branches start from and merge into
  `development` (deploys to dev on push). `main` is production; releases go `development` → `main`.
### Account rule: `egrouptechlab` only

This machine has more than one `gh` account. **Every `gh` command runs as `egrouptechlab`, and
nothing else is acceptable**, whichever account is active.

1. **Confirm the identity once per skill run, before any `gh` call:**
   ```bash
   GH_TOKEN=$(gh auth token --user egrouptechlab) gh api user --jq .login
   ```
   It must print exactly `egrouptechlab`. Anything else, or an error → **stop**. Tell the user to run
   `! gh auth login` and sign in as `egrouptechlab`. Do no GitHub work until it passes.
2. **Prefix every `gh` command** with the token (shell state doesn't carry between commands). Inside
   the clone `gh` takes the repo from `origin`; elsewhere add `--repo egrouptechlab/creaw-merl-backend-service`:
   ```bash
   GH_TOKEN=$(gh auth token --user egrouptechlab) gh issue view 12 --repo egrouptechlab/creaw-merl-backend-service
   ```
3. **Never:**
   - run a bare `gh` command (it would use whichever account is active);
   - run `gh auth switch` or change the active account;
   - retry a failed call without the prefix, or with another account's token;
   - print the token, write it to a file, or put it in settings or env files.

| Thought | Reality |
|---|---|
| "The active account is probably egrouptechlab anyway" | Probably isn't the rule. Prefix it |
| "It's only a read, a bare `gh` is fine" | Reads run under the rule too |
| "The prefixed call failed, I'll try without it" | Stop and ask; never fall back |
| "I'll switch accounts to make it work" | Never switch; the user's active account is theirs |
- `git push` uses SSH and needs no token.
- Labels: only GitHub's defaults exist (`bug`, `enhancement`, `documentation`, `question`, …). Ask
  before creating any new label.

## Reference files

Load only what the task needs:

- `references/conventions.md`: how code is written here (layout, services, DTOs, lists, PATCH,
  auditing, permissions, Redis, config, logging, naming).
- `references/testing.md`: test patterns, support classes, what tests can't prove, Postman runs.
- `references/ripple-map.md`: which dependent service or artefact a change affects, and what each
  needs.

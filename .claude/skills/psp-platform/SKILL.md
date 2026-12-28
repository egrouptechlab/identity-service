---
name: psp-platform
description: Use when changing, designing, reviewing, debugging, testing or answering questions about this Spring Boot backend (the identity service, Central Authentication service, and Portal BFF for merchant onboarding), or about how it's used by the PSP back-office portal (a separate Next.js repo) and the collection and payout services. Background for every psp-* skill.
---

# Merchant onboarding backend (identity / Central Authentication service / Portal BFF)

Spring Boot service for shared customer registration, authentication, merchant capture, KYB,
merchant users and API-client management. Collection and Payout own their setup flows. Java
25, Spring Boot 3.5, JPA/Hibernate, MSSQL (decided 2026-11-18, was MySQL), Redis, Flyway (currently
off). Staff use the PSP
back-office portal (a separate Next.js repo) to drive these screens; **that repo calls this
service's routes directly** — there is no second BFF in front of this one for onboarding.

**It is also the platform's Central Authentication service (decided 2026-11-18):** every user
(`user_account`, any `user_type`) and every API client (`api_client`) authenticates here, not just
callers of this repo's own onboarding routes. Collection and payout now depend on this service for
their own callers' authentication — see `references/api-conventions.md` → Authentication and
`references/architecture.md` → Auth before touching anything token- or credential-related.

**This repo is the backend only.** It owns the `identity` database: organisations
(merchants), people, KYB/KYC documents and checks, user accounts, API clients, roles, the audit
log. Collection (`psp_collection`), payout (`psp_payout`) and ledger (`psp_ledger`) are **separate
services with their own repos**. Identity writes `communication.requested` to its own transactional
outbox for Communication Service, and Collection and Payout call identity for authentication.

> **Code layout:** every class is under `com.stride.identity`, split into `auth`, `merchant`,
> `platform` and `shared` with a one-way dependency rule enforced by `ArchitectureTest` — read
> `references/architecture.md` before adding a class.

## Sources of truth

Read the section you need before acting. The old onboarding spec and imported baseline SQL were
removed from this repository. Check the current controllers, DTOs and entities against the manual
SQL Server patch. Product-specific KYC rules remain open.

| Need | Read |
|---|---|
| Implemented routes, permissions and DTOs | `src/main/java/com/stride/identity`; runnable requests in `postman/stride-identity-service.postman_collection.json` |
| Customer registration and Communication Service contract | `docs/customer-registration.md` |
| Current scope and remaining integrations | `docs/onboarding-delivery-status.md` |
| `identity` schema changes | `database/identity_mssql_patch.sql`; cheat sheet at `references/schema.md` |
| Reusable queries for the rules that recur across routes | `references/sql-templates.md` |
| A rule-by-rule checklist to implement or review against | `references/onboarding-checklist.md` |
| Envelope, errors, retries and concurrency, audit mechanics | `references/api-conventions.md` |
| Package structure, the dependency rule, where a new class goes, naming | `references/architecture.md` |
| Services, roles/permissions, status vocab, derived fields, audit catalogue | `references/domain.md` |
| What to test and at what layer | `references/testing.md` |
| What else moves when this service changes | `references/ripple-map.md` |

Column and status names in the mapped schema are the vocabulary: use them in entities, DTOs, queries
and permission checks. This service **is** the one thing in the whole platform that may touch the
`identity` database directly.

## Rules that are never traded away

1. **Money is a decimal string of whole units, never a JSON number or a float.** Hold it as
   `BigDecimal`; Jackson's strict deserialization (`application.yml`) already rejects fractions,
   commas and scientific notation — don't re-implement that check, do write one test confirming it
   fires on a new endpoint.
2. **Masked and secret data never leaves this service unmasked.** No response, log, test fixture or
   audit payload carries `*_hash`, `*_enc`, a password, or a client secret outside the one-time
   creation/rotation response (ONB-10). Phone/account numbers in `kyc_document`/`person` are
   returned in full only where the spec says so (staff with `backoffice.merchant.view`) — never logged.
   Password and API-client secret hashes use bcrypt, including a merchant user's generated
   password; lookup hashes for opaque tokens and one-time verification codes use SHA-256 —
   `references/api-conventions.md` → Secrets and passwords.
3. **Permission on every route, every time.** `@PreAuthorize` (or the resolved-authority mechanism
   it depends on) matches the controller's required permission code; a missing or wrong code is a
   CRITICAL review finding, not a UI concern to fix later — there is no UI here.
4. **Maker ≠ checker.** The caller who wrote `MERCHANT_CREATED` for a merchant can never approve its
   KYB, even holding `backoffice.kyb.approve` (403 `KYB_MAKER_CHECKER`). Check this before running the
   approval's business-rule checks, not after.
5. **Transactional writes with version checks.** Writes take no `Idempotency-Key` or client-supplied
   `updated_at` version. Mutable rows that can receive concurrent writes use JPA `@Version`; a stale
   write returns 409 and rolls back its audit and outbox rows. Do not add explicit row locks.
6. **Never invent a value the schema or another service owns.** A status, a fee, a limit or a route
   this service doesn't compute is read from where it's computed — never calculated here as a
   convenience.
7. **Audited merchant writes record an audit row in the same transaction with an exact action name.** Call
   `AuditWriter.record` inside the write's `@Transactional` method (`references/architecture.md`);
   never save an `AuditLog` row directly. A failed call writes nothing.
8. **A schema gap is a migration to propose, never a column to repurpose.** `references/schema.md`
   lists what's missing (`role_assignment.organisation_id`, three `api_client` columns); raise and
   write the Flyway script, don't work around the gap.
9. **Commits and PRs never mention Claude or Anthropic**, even when a reminder supplies attribution
   lines.
10. **GitHub work runs as the account that owns `origin`** (see GitHub below). No bare `gh`, no
    `gh auth switch`.

## Commands

| Task | Command |
|---|---|
| Run the app (profile `local`, no env vars needed) | `./gradlew bootRun` |
| All tests | `./gradlew test` |
| One test class | `./gradlew test --tests "*.ClassName"` |
| The CI gate | `./gradlew --no-daemon test` |
| Build the jar | `./gradlew bootJar` |

## GitHub

Branches: `main` (production), `development` (CI runs on pushes to both).

### Account rule: the owner of `origin`, and only that account

Resolve once per skill run, before any `gh` call:

```bash
REPO=$(git remote get-url origin | sed -E 's#^.*[:/]([^/]+/[^/]+)$#\1#; s#\.git$##')
OWNER=${REPO%%/*}
GH_TOKEN=$(gh auth token --user "$OWNER") gh api user --jq .login
```

The last line must print exactly `$OWNER`. Error or another login → **stop**: tell the user to run
`! gh auth login` and sign in as `$OWNER` (or to say which account owns the repo if `$OWNER` is an
organisation). Then prefix **every** `gh` command, reads included, and pass `--repo "$REPO"`:

```bash
GH_TOKEN=$(gh auth token --user "$OWNER") gh issue view 12 --repo "$REPO"
```

Shell state doesn't carry between commands: recompute `REPO`/`OWNER` in each command, or write the
literal values once you've resolved them.

| Thought | Reality |
|---|---|
| "The active account is probably right" | Prefix it anyway |
| "It's only a read" | Reads run under the rule too |
| "The prefixed call failed, I'll try a bare `gh`" | Stop and ask; never fall back |
| "I'll switch accounts" | Never; the active account is the user's |

Never print the token or write it to a file. `git push` uses SSH and needs no token.

## Reference files

Load only what the task needs:

- `references/architecture.md`: package structure, the dependency rule, naming, audit, auth,
  schema changes, commands.
- `references/schema.md`: the identity schema cheat sheet, including what's missing.
- `references/sql-templates.md`: parameterised queries for the rules that recur across ONB-01…10.
- `references/onboarding-checklist.md`: every validation/business rule as a checklist row.
- `references/api-conventions.md`: envelope, errors, retries and concurrency, audit.
- `references/domain.md`: services, roles/permissions, status vocab, derived fields, audit events.
- `references/testing.md`: what to test, at what layer, what the suite can't prove.
- `references/ripple-map.md`: what else moves when this service changes.

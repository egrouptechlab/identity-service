# How this backend is built

Spring Boot 3.5, Java 25 (`build.gradle.kts`): JPA/Hibernate (`ddl-auto: validate` — Hibernate never
changes the schema, only checks entities match it), Flyway (currently `enabled: false`; migrations
in `db/migration` are kept ready, applied by hand for now), Redis (sessions/opaque tokens — **no
JWT**), Spring Security, AOP (for `@Auditable`), Actuator + Micrometer/Prometheus. Lombok 1.18.46
(pinned above Boot's managed version for JDK 25). One runnable jar (`tasks.jar { enabled = false }`;
`bootJar` excludes Lombok); `docker/Dockerfile` copies it as `app.jar`.

**Everything under `src/main/java/com/egroup/creawmerl` is the old CREAW MERL app** (790 files) —
an NGO monitoring/evaluation backend this repo is being repurposed from. `build.gradle.kts`'s group
is `com.stride`; new code lands under `com.stride.onboarding` (confirmed, module brief
`00-foundation` part 1) — nothing under that package exists yet. **Don't extend a MERL class to fit
onboarding.** Removing MERL code is its own change, done deliberately (see `psp-implement/modules/
00-foundation.md`), not a drive-by during a feature.

## Sources of truth

| Need | Read |
|---|---|
| Every onboarding route (ONB-01…10), the envelope, business rules, permissions, audit events | `docs/Merchant Onboarding API — Backend Spec.md` |
| `identity` tables and columns | `docs/sql/identity.sql`, cheat sheet at `references/schema.md` |
| Common queries for the rules above | `references/sql-templates.md` |
| A rule-by-rule checklist to implement or review against | `references/onboarding-checklist.md` |
| Envelope, errors, retries and row locks, audit mechanics | `references/api-conventions.md` |

The spec's implementation rules beat its feature text; the spec beats the schema for *names* only
where they disagree (the spec is explicit about every such gap — see `references/schema.md` →
Open questions); the schema wins for what tables and columns actually exist today. When a design
needs a column or table that isn't in `identity.sql`, that is a migration to propose and confirm,
never an assumption to code around.

## The established module pattern (from the MERL code — a pattern to reuse, not code to reuse)

The MERL app and its `ModuleBoundariesTest` (ArchUnit, `src/test/java/com/egroup/creawmerl/
ModuleBoundariesTest.java`) establish a real, enforced convention worth carrying into the new
package:

- **One package per module**, each with direct role subpackages: `controller`, `dto`, `service`,
  `repository`, `model`/`entity`, `mapper`, `config`, `event`. No feature sub-folders inside a
  module beyond that.
- **Modules sit in tiers**; a module may depend only on a strictly lower tier (or its own tier,
  with a named exception). ArchUnit fails the build if a new module has no tier entry, or if a
  dependency crosses tiers the wrong way, or if a `@Entity`/`*repository*` class is used outside
  its own module.
- **Audit is AOP, not a hand-written insert.** A service method that changes rows is annotated
  `@Auditable` (`payloadIndex` points at the argument to record, `performedByIndex` at the acting
  user when no one is signed in). `AuditAspect` binds a `ScopedValue<AuditContext>` around the call,
  ordered first so it wraps the `@Transactional` proxy — the actual `audit_log` row is written by an
  entity listener reading that context, not by the annotated method itself. Follow this shape for
  the onboarding `audit_log` writes (`references/api-conventions.md` → Audit) rather than inserting
  a row next to the business write by hand.

**Confirmed:** the package root is `com.stride.onboarding`. **Still open — raise, don't decide
alone:** the module/tier list for the identity domain (`merchants`, `documents`, `kyb`, `access` or
similar — the spec's own section headings are a reasonable starting point: *Merchants and KYB*,
*Setup and access*, *Permissions and audit*), and whether `ModuleBoundariesTest` is extended in
place or a parallel test is added for the new root package.

## Auth: this service is the platform's Central Authentication (decided 2026-11-18)

The spec's `Authorization: Bearer <token>` is an **opaque token**, matching the existing MERL auth
stack: `HeaderAuthFilter` validates the token against a Redis-backed session
(`RedisUtil`/`RedisKeys`, no JWT), then a `RequestAuthorityResolver` resolves the signed-in user's
authority codes for the request and populates the security context — which is what makes the
spec's `@PreAuthorize("hasAuthority('psp.merchant.edit')")` work. Reusing that shape (likely, since
it's already built and the token shape matches) is still to be confirmed before coupling new code
to the MERL classes — but the **scope** of what it authenticates is now settled, not hedged: this
service is the platform's **Central Authentication service** for both principal types in
`identity.sql` — `user_account` (every `user_type`) and `api_client`. Collection and payout now
depend on this service to authenticate their own callers; this service no longer just checks
permissions for its own onboarding routes. See `references/api-conventions.md` → Authentication for
what's confirmed and what's still open (token validation story for other services, scopes an API
client's token carries) — don't design those from guesswork.

Secrets: every hash this service produces (`password_hash`, `pin_hash`, `client_secret_hash`,
`client_key_hash`) uses **bcrypt** (decided 2026-11-18) — not argon2id as the spec document still
says in places. See `references/api-conventions.md` → Secrets and passwords.

## Request flow (once routes exist)

1. `@RestController` method → `@PreAuthorize` (permission code from `references/api-conventions.md`)
   → `@Valid` request DTO (Jakarta Validation; a failure becomes 422 `VALIDATION` via the shared
   `@RestControllerAdvice`) → service method (`@Auditable` where it writes) → repository
   (Spring Data JPA) → response DTO, mapped to the spec's exact JSON shape.
2. No idempotency or optimistic-locking checks (decided 2026-11-24); where two writes could clash on
   one row, the service loads it with a row lock — see `references/api-conventions.md`.
3. A route that needs data from another service (collection, payout) calls out directly or, for
   anything that shouldn't block the response, writes to `outbox_event` for that service to pick up
   — never invents a local table standing in for the other service's schema.

## Testing shape

See `references/testing.md`.

## Migrations

Flyway is `enabled: false` (`application.yml`); `db/migration` holds scripts kept ready but applied
by hand "for now." A schema change this work needs (the `role_assignment.organisation_id` and
`api_client` columns in `references/schema.md` → Open questions) is still a migration script added
to `db/migration`, numbered after the existing `V3__document_verify_permission.sql` — write it and
confirm it with the user even while Flyway itself stays off; don't modify `identity.sql` directly or
assume the column already exists.

## Commands

| Task | Command |
|---|---|
| Run the app (profile `local` needs no environment variables) | `./gradlew bootRun` |
| All tests | `./gradlew test` |
| One test class | `./gradlew test --tests "*.ClassName"` |
| The CI gate (what `.github/workflows/ci.yml` runs) | `./gradlew --no-daemon test` |
| Build the jar | `./gradlew bootJar` |

## GitHub

Branches: `main` (production) and `development`; CI runs on pushes to both. Follow the same
account-ownership rule as any `gh` call in this environment: resolve `REPO`/`OWNER` from
`git remote get-url origin` and verify the active `gh` login matches before the first call in a
session; never fall back to a bare `gh` or `gh auth switch` on failure — stop and ask.

```bash
REPO=$(git remote get-url origin | sed -E 's#^.*[:/]([^/]+/[^/]+)$#\1#; s#\.git$##')
OWNER=${REPO%%/*}
GH_TOKEN=$(gh auth token --user "$OWNER") gh api user --jq .login   # must print $OWNER
```

## Reference files

- `references/schema.md`: the identity schema cheat sheet, including the columns the spec needs
  that don't exist yet.
- `references/sql-templates.md`: parameterised queries for the rules that recur across ONB-01…10.
- `references/onboarding-checklist.md`: every validation/business rule as a checklist row.
- `references/api-conventions.md`: envelope, errors, retries and row locks, audit.
- `references/testing.md`: what to test and at what layer.
- `references/ripple-map.md`: what else moves when this service changes.

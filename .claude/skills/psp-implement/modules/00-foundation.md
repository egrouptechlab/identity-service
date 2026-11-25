# Module brief 00: foundation (turn the MERL backend into the onboarding backend)

Everything every ONB route stands on. Sources: `docs/Merchant Onboarding API — Backend Spec.md` →
*Conventions*, *Permissions and audit*, *Implementation notes (Spring Boot)*; `docs/sql/
identity.sql`; the current `com.egroup.creawmerl` code (what to decide about reusing vs. removing).

Do this first. Brief `01-onboarding` assumes it. Each numbered part is its own PR (or at least its
own commit series), in this order.

## Status

- **Part 1 (package and naming) is done.** Package root `com.stride.onboarding` (nothing under it
  exists yet), app/image `stride-onboarding-service`, database `stride_onboarding` on MSSQL
  (`mssql-jdbc`/`SQLServerDialect`; `flyway-mysql` dropped, `flyway-sqlserver` not yet added —
  Flyway stays disabled until the database is actually converted). See `feature/
  00-foundation-naming`.
- **Part 2 (shared envelope and errors) is done.** `com.stride.onboarding.shared`: `ApiResponse<T>`
  record, `FieldErrorDto`, `ErrorCode` (every value from the spec's status table), `ApiException`
  and its subclasses (`NotFoundException`, `ForbiddenException` incl. `makerChecker()`,
  `ValidationException`, `IdempotencyConflictException`, `StaleVersionException`),
  `GlobalExceptionHandler` (`@RestControllerAdvice`), `ApiResponses` (success helper). Covered by
  `SharedWebTest` (envelope shape, the full status/errorCode mapping, strict JSON). Duplicate-key
  detection uses Hibernate's `ConstraintViolationException.getKind() == UNIQUE`, not a MySQL error
  number, since the database is MSSQL.
- **Part 3 (idempotency store) is done.** `com.stride.onboarding.shared.idempotency.IdempotencyService`
  (Redis-backed, 24h TTL): `checkReplay(callerKey, idempotencyKey, requestBody)` returns the stored
  response on a same-body replay, throws `IdempotencyConflictException` on a different body, or
  empty to proceed; `remember(...)` stores the response — the caller is responsible for calling it
  only after its write transaction commits. `callerKey` is whatever string the caller passes; how a
  route resolves "the caller" is part 6 (auth)'s concern, not this one's. New shared infra this part
  needed: `shared.redis.RedisUtil` (a fresh, minimal wrapper — never the MERL one) and
  `shared.util.Hashing`.
- **Part 4 (optimistic-locking helper) is done.** `com.stride.onboarding.shared.locking.OptimisticLock
  .check(clientUpdatedAt, currentUpdatedAt, currentRecord[, message])`: compares the two `Instant`s
  directly (no JPA `@Version`, since no entity exists yet to decide that against) and throws
  `StaleVersionException` on any mismatch, including a missing client value. Entity-agnostic by
  design so it needs no database or Spring context to test.
- **Part 5 (audit) is done, with a deliberate scope split.** `com.stride.onboarding.shared.audit`:
  `AuditAction` (the full catalogue from `references/domain.md`), `AuditEntry` (one row, matching
  `audit_log`'s columns exactly), `AuditWriter` (`@Transactional(MANDATORY)` JDBC insert; resolves
  `ip_address`/`user_agent` from the current request, falls back `user_account_id` to whatever
  `Auditable`/`AuditAspect`/`AuditContext` bound, then to `null` — a system write), and the thin
  `Auditable` annotation/`AuditAspect`/`AuditContext` plumbing that lets a service method override
  the actor while no signed-in session exists (part 6 isn't built). **Confirmed with the user:**
  literal reuse of MERL's `@Auditable` wasn't possible anyway — its `audit_logs` table/columns and
  its `BaseEntity`-driven `@PostPersist`/`@PostUpdate` listener don't match this schema's
  `audit_log` or this repo's entity-free state. **Deferred to brief `01-onboarding`, with the first
  real entity:** the entity-listener half that auto-derives old/new state and calls `AuditWriter`
  without an explicit call — there's nothing to attach `@PostPersist`/`@PostUpdate` to yet. Tests
  cover `AuditWriter`'s business logic only (actor/request-context fallbacks, JSON storage,
  transaction propagation, failure propagation); the aspect/context plumbing has no test of its
  own, same as `RedisUtil`.
- **Part 6 (auth) is partly done, deliberately scoped to session/token mechanism only.**
  `com.stride.onboarding.shared.security`: `AccessSession` (principal type USER/API_CLIENT + id +
  family id), `RequestAuthorityResolver` interface + `NoAuthorityResolver` placeholder (returns no
  authorities until `role_assignment` has an entity — fails closed, never silently open),
  `HeaderAuthFilter` (bearer token → Redis session → security context, mirroring MERL's shape).
  **Confirmed with the user:** reuse the MERL auth shape (rebuilt fresh, never its classes);
  other services authenticate via an introspection endpoint (not shared Redis access); sign-in, API
  -client credential exchange and the introspection endpoint itself are deferred to brief
  `01-onboarding`, since all three need entities (`user_account`/`api_client`) that don't exist yet.
  **`HeaderAuthFilter` is deliberately not a Spring bean yet and nothing wires it into a filter
  chain** — MERL's own `SecurityConfig` still protects every route with an unscoped chain, and
  registering a second one now would be ambiguous, not additive. Wiring it in is foundation part 8
  or `01-onboarding`'s job.
  **A real bug this surfaced and fixed:** `CreawMerlApplication`'s `@SpringBootApplication` only
  scanned `com.egroup.creawmerl`, so every `com.stride.onboarding` bean built in parts 2-5 was
  silently absent from the running app (tests never caught it — they construct/import classes
  directly). Fixed via `scanBasePackages`/`@ConfigurationPropertiesScan(basePackages=...)` on that
  class. That in turn surfaced bean-name collisions (`AuditAspect`, `AuditWriter`,
  `GlobalExceptionHandler`, `RedisUtil` all share a simple name with a MERL class) and a global
  `@RestControllerAdvice` fighting MERL's own — both fixed with explicit bean names and
  `@RestControllerAdvice(basePackages = "com.stride.onboarding")`. That scoping in turn means
  `GlobalExceptionHandler` can't catch `HttpRequestMethodNotSupportedException`/
  `HttpMediaTypeNotSupportedException`/`NoResourceFoundException` (raised before a handler is
  resolved, where scoped advice structurally doesn't apply) until part 8 lets it unscope — those
  three handlers were removed rather than left as dead code; see the class's comment.
- **Part 7 (migrations) is done — written and confirmed, not applied.** `db/migration/
  V4__role_assignment_organisation.sql` (nullable `organisation_id` FK + index on
  `role_assignment`) and `V5__api_client_secret_rotation.sql` (`previous_secret_hash`,
  `previous_secret_expires_at`, `last_used_at` on `api_client`), both MySQL dialect (matching
  `identity.sql`'s current dialect and the existing `V3__document_verify_permission.sql` — not
  yet translated to T-SQL; that happens with the rest of the schema when the database is actually
  converted to MSSQL). **Confirmed with the user: Flyway stays `enabled: false`** — turning it on
  now would try to apply V1-V5 against the current live MySQL database mid-transition, with no
  Flyway baseline there.
- **Part 8 (remove MERL) is deliberately deferred, not started.** `com.egroup.creawmerl` is CREAW's
  live NGO M&E system (portal + field app), still deployed; deleting it now would remove that
  production functionality with `01-onboarding` having zero real routes to replace it, and no
  cutover plan or stakeholder sign-off exists yet. **Confirmed with the user (2026-11-19): hold off
  entirely** until there's an actual cutover plan — don't bundle this into the foundation branch.
  Foundation parts 1–7 stand on their own as infrastructure either way.

## Goal

A request from the portal frontend, carrying a bearer token and the right permission code, reaches
a route under `com.stride.onboarding`, gets the envelope/validation/idempotency/locking/audit
treatment every route needs, and every later route can reuse it without re-deciding any of these
parts. This
service also issues and/or validates that bearer token in the first place, for both users and API
clients (decided 2026-11-18: this is the platform's Central Authentication service — see
`references/api-conventions.md` → Authentication) — collection and payout will come to depend on
it too, not just the portal's onboarding screens.

## Parts

1. **Package and naming — done.** Package root `com.stride.onboarding`, application name
   `stride-onboarding-service`, database `stride_onboarding` on MSSQL, replacing
   `creaw-merl-backend-service`/`creaw_merl_platform` (`application.yml`, `docker/stack.*.env`,
   `README.md`, CI/deploy image tags).
2. **Shared envelope and errors — done.** `ApiResponse<T>` record, `@RestControllerAdvice` mapping
   `MethodArgumentNotValidException` → 422 `VALIDATION` with dotted field paths, and the rest of
   the status/`errorCode` table in `references/api-conventions.md`. One class, reused by every
   controller.
3. **Idempotency store — done.** The `(user, Idempotency-Key) → (body hash, response)` table or
   Redis key, 24 h TTL, checked before a write transaction opens (`references/api-conventions.md`).
4. **Optimistic locking helper — done.** Compare an incoming `updated_at` against the row's current
   value (or expose a JPA `@Version` as `updated_at`); shared across every PATCH.
5. **Audit — done (entity-listener half deferred to brief `01-onboarding`).** Confirm whether to
   reuse the MERL `@Auditable`/`AuditAspect`/`ScopedValue` pattern (`references/architecture.md`)
   under the new package, or build an equivalent; either way, one mechanism, used by every write,
   never a hand-rolled insert per route.
6. **Auth — now scoped as Central Authentication (decided 2026-11-18); session/token mechanism
   done, routes deferred to `01-onboarding`.** Confirm whether to reuse
   the MERL Redis-session + `HeaderAuthFilter` + `RequestAuthorityResolver` stack
   (`references/architecture.md` → Auth), re-populated with `psp.*` codes, so
   `@PreAuthorize("hasAuthority('psp.merchant.edit')")` works as the spec prescribes — or build new.
   Whichever is chosen, it must now also cover: user sign-in issuing the session (every
   `user_type`, not just staff), API-client credential exchange (`client_id`/bcrypt-verified
   `client_secret` → a token, ONB-10), and a way for collection/payout to authenticate *their own*
   callers against this service (introspection endpoint, or shared session store access — raise
   which, don't assume). Every hash this part produces is bcrypt, not argon2id
   (`references/api-conventions.md` → Secrets and passwords). This is a bigger foundation decision
   than before the scope changed — treat it as its own PR, not folded into a feature's diff.
7. **Migrations — done.** Write (don't yet necessarily apply — Flyway is `enabled: false`) the
   scripts for the schema gaps in `references/schema.md`: `role_assignment.organisation_id`, and
   `api_client.previous_secret_hash`/`previous_secret_expires_at`/`last_used_at`. Confirm whether
   Flyway turns on as part of this work or stays manual for now.
8. **Remove MERL — deliberately deferred.** Pillars, participants, channels/notification,
   reporting, the MERL mock reference-list config in `application.yml`, MERL migrations and tests.
   Confirmed with the user (2026-11-19): not yet — CREAW MERL is still a live, deployed system with
   nothing in `01-onboarding` built to replace it. Revisit once there's an actual cutover plan.

## Done when

- A route under the new package returns the shared envelope for success and every error in
  `references/api-conventions.md`'s table. **Done** — no real route exists yet, but the mechanism
  (`ApiResponse`, `GlobalExceptionHandler`) does, proven against a probe controller.
- Idempotency and optimistic-locking helpers exist, with tests, and are used by at least one real
  route (built in brief `01-onboarding`). **Helpers done; "used by a real route" is `01-onboarding`'s
  job, not this brief's.**
- The audit mechanism and the auth stack are each a confirmed decision (reuse or replace), not an
  open question carried into feature work. **Done** — both confirmed; see parts 5 and 6 above for
  exactly what was built now vs. deferred to `01-onboarding`.
- The migrations for the known schema gaps exist, reviewed, even if not yet applied. **Done** —
  `V4`/`V5`, confirmed, not applied.
- `./gradlew --no-daemon test` is green. **Done**, on every part's commit.

Parts 1–7 are complete. Part 8 (remove MERL) is deliberately deferred — see its entry above.

## Raise these; don't decide them alone

All resolved during parts 1–7 (kept here as the record of what was decided and when):

- **Package name and app/database rename** (2026-11-18): `com.stride.onboarding`,
  `stride-onboarding-service`, `stride_onboarding` on MSSQL.
- **Audit: reuse MERL's `@Auditable`/auth stack or replace it** (2026-11-19): neither, literally —
  rebuilt fresh under the new package (schema/entity differences made literal reuse impossible
  anyway); the entity-listener half waits for `01-onboarding`'s first entity.
- **How collection/payout authenticate their callers** (introspection vs. shared store;
  2026-11-19): introspection endpoint — but the endpoint itself waits for `01-onboarding`'s
  `api_client` entity, same reasoning as sign-in.
- **Whether Flyway turns on now or stays manual** (2026-11-19): stays manual; no baseline exists
  for the current live database mid-transition to MSSQL.
- **The order and timing of MERL removal** (2026-11-19): deferred entirely — CREAW MERL is still a
  live, deployed system with nothing in `01-onboarding` built to replace it yet.

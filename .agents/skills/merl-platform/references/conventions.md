# How code is written in creaw-merl-backend-service

Lookup material. The plan (`docs/backend-modules-plan.md`) holds the full rules and wins on conflict.
Match the code around you before any rule here.

## Contents

- Layout and module boundaries
- Services
- DTOs, validation and mapping
- Lists and PATCH
- Entities and schema
- Values: tables, enums, config lists
- Authorization
- Auditing
- Transactions and messages
- Redis, configuration and secrets
- Logging
- Contract fidelity
- Naming and style

## Layout and module boundaries

```
com.egroup.creawmerl
├── shared/      envelope, errors, BaseEntity, RecordStatus, Redis, Masking, Hashing, TextUtils,
│                ValidationPatterns, PermissionCode. No business rules; depends on no module
├── platform/    auth, usermanagement, security, audit (read API + write/), reference, pillar,
│                location, documents, pipeline, projects, people, participants, enrolment,
│                referrals, programmes, feedback (planned)
├── pillars/     vawg, wee, wros (flat role packages: controller, dto, service, repository,
│                model, mapper, config)
├── reporting/   cross-pillar reports and pillar summaries
└── channels/    notification (outbound SMS/email only)
```

- A module has only the role packages it needs: `controller`, `service`, `repository`, `model`, `dto`,
  `mapper`, `event`, `config`.
- **Tiers** (checked in review; no test enforces them): 0 `shared` · 1 auth, usermanagement, security, audit,
  notification · 2 pillar, location, documents, pipeline, projects, people · 3 participants,
  enrolment, referrals · 4 vawg, wee, wros, programmes (never depend on each other) · 5 reference,
  reporting, feedback. A module depends only on lower tiers or its own (not within tier 4).
- **A new module gets a tier deliberately**, recorded in `docs/architecture.md` and the plan.
- Lower needs an answer from higher: the lower module declares an interface, the higher implements it
  (`PillarDirectory`, `PillarEnrollmentExtension`). Lower must tell higher something happened: publish
  an event (`UserDisabledEvent` → `auth.UserEventListener`), handled inside the publisher's transaction.
- `/field` controllers live in their owning module beside the portal controller. There is no
  mobile package, and no `ussd` or `whatsapp` package: those are the separate channels service.
- Pillar packages are flat: no `training/`, `grants/`, `field/` sub-packages. Use descriptive class
  names instead (`WeeBdsVisitCaptureResultDto`).

## Services

- Services return DTOs and throw `ApiException` subclasses. They never return `ResponseDto` or an
  `HttpStatus`, so every channel can wrap the same result.
- One focused class per job. A lifecycle splits by step plus a query service
  (`CaseIntakeService`, `CaseReferralService`, `CaseClosureService`, `CaseQueryService`).
- Controllers call the focused service directly. No facade, no single-implementation interface
  (an interface needs a second implementation, a test fake, or an announced one).
- A method reads top to bottom: load → check the row's pillar → apply → domain and safeguard rules →
  save. Don't repeat the route permission check in the service.
- Extract a shared workflow base class at the **second** use, not the first.
- Reused user-facing messages go in `shared.util.UserMessages`; a one-off message stays inline.
- Clock: inject `Clock`, never `Instant.now()`, so tests can move time.

## DTOs, validation and mapping

- One request or response per file in `dto/`. No nested holder classes.
- Lombok `@Data` POJOs, one validation annotation per line (`@NotNull`, `@NotBlank`, `@Size`,
  `@Pattern(regexp = ValidationPatterns.…)`). Small value records may stay records.
- Keep `@Builder` only where named construction needs it, `@Jacksonized` only when Jackson binds
  through it. Sensitive DTOs suppress `toString()` for secrets and personal data.
- Validate with annotations and `@Valid` at the controller, including nested answers. Never parse raw
  JSON or hand-write field allowlists.
- Unknown JSON fields → 422 (strict JSON is global). Unknown query keys are ignored.
- All entity ↔ DTO mapping lives in one mapper per entity. Services never build DTOs inline.
- A masked value (containing `•`) sent back in a write → 422.

## Lists and PATCH

- **Lists:** a filters POJO (`shared.dto.FiltersDto`/`PagedFiltersDto`, or a module `*FiltersDto`)
  bound with `@Valid @ModelAttribute`, a repository `findWithFilters(@Param("filters") …, Pageable)`
  JPQL query using `:#{#filters.x}`, and `PaginatedResponseDto.from(page, mapper::toDto)`. Rows in id
  order; `page` 1–1,000,000, `pageSize` 1–100.
- **PATCH:** `null` leaves a field unchanged; `""` clears an optional text field (`TextUtils`
  trim-to-null in the mapper). Required text uses `ValidationPatterns.NOT_BLANK` so it can't be
  blanked. Optional PATCH fields use null-tolerant constraints.
- **No CSV export in the backend.** The portal builds exports from list results.

## Entities and schema

- **Code takes names from tables, never the reverse.** `vawg_legal_cases` → `vawg.model.LegalCase`,
  `activity_type_id` → `activityTypeId`. The API keeps its own names in routes and DTOs.
- Every table except `audit_logs` has `id`, `created_at`, `updated_at`, `status`,
  `status_description`, `is_deleted` (`BaseEntity`). Deletes are soft. Most reads require `ACTIVE`
  and not deleted.
- `@Column` declares only `name`, `updatable = false` where fixed, and a `columnDefinition` that
  validation needs (`CHAR(36)` client ids). Never `length`, `nullable`, `precision`, `scale`.
- **Schema changes:** update `docs/creaw.sql` (canonical, fresh databases) **and** add
  `docs/sql/YYYY-MM-DD-<what>.sql` for existing databases. Hand-run, re-runnable where possible.
  Hibernate `validate` stops startup on a mismatch, so the script ships with the code.
- Idempotency columns (`client_id`, `sync_ref`, `local_ref`, `source_client_id`) are the source of
  truth for replays. Redis only where there's no column.

## Values: tables, enums, config lists

| The value is… | Make it |
|---|---|
| Added or retired by admins at runtime, or many rows | A table with its own routes |
| A short list that changes only with a release (case types, business sectors) | A Java enum in the owning module; column is plain `VARCHAR`, stored as the UPPER_SNAKE name, same in the API. No converters, no `@JsonValue` |
| Display-only | A config list under `merl.reference.lists.*` |

A wrong value in a body is a 422 naming the allowed values. A constant that rows use is never removed.

## Authorization

- Codes are an area plus action (`RECORD_READ`, `PARTICIPANT_WRITE`) or an approval step
  (`GRANT_APPROVE`), declared in `shared.security.PermissionCode` and seeded into `permission`.
- `RoutePermissionManager`: route → area, HTTP method → action (`GET`/`HEAD` READ, `POST` WRITE,
  `PUT`/`PATCH` UPDATE, `DELETE` DELETE). First match wins, so put a specific rule before a broad
  one. A route naming a pillar needs the code for that pillar.
- Delete is `DELETE /x/{id}`; restore is `POST /x/{id}/restore` (the area's DELETE). An approval step
  gets its own `POST` route and code.
- Services narrow rows with `PermissionEvaluator.findPillarsWith(code)`: another pillar's row → 404,
  a new row in a pillar the caller can't write → 403.
- Keep the safeguards: you grant only what you hold (`coversAccessOf`), you can't change your own
  access, system roles are locked, maker ≠ checker.
- 401 no or bad token · 403 missing permission · 404 row missing or outside your pillars.
- A new permission code needs a seed change in `docs/creaw.sql` and a `docs/sql/` script, and the role
  matrix in `docs/auth-and-permissions.md` updated. Ask before changing which roles hold it.

## Auditing

- Entities register `@EntityListeners(AuditEntityListener.class)` and return their logical table name
  (an `Entity.TABLE` constant). Inserts, updates and soft deletes are written automatically through
  `AuditWriter`, in the same transaction; a failed audit write fails the change.
- Mark write methods `@Auditable` (`payloadIndex` = the request DTO argument, `performedByIndex` when
  nobody is signed in). Never point `payloadIndex` at credentials.
- `endpoint` is the route template (`/referrals/:id`) or a channel operation name
  (`ussd/session-rating`), never a concrete path.
- Security events (failed logins, lockouts, refresh reuse, failed deliveries) go to logs and metrics,
  not audit rows.

## Transactions and messages

- One request, sync item or channel API call = one `@Transactional` service call covering the row, its
  related rows and its audit entry. Redis side effects inside it roll the change back on failure.
- Messages leave after commit: `NotificationService.sendOtpAfterCommit`. No module calls an SMS or
  email provider directly.
- Open Session in View is off: load everything in the service.

## Redis, configuration and secrets

- Every key is built in `shared.redis.RedisKeys`, identifiers hashed. Prefixes: `auth:`,
  `audit:reveal:`, `sync:rejected:`, `rate:`, `channel:`.
- Tunables are `merl.*` properties with safe defaults in `application.yml`, overridable per profile
  (`local`, `dev`, `prod`). There's no config server.
- Connection details and secrets are environment variables, never in profile files or code. A new
  variable goes in the README's table and the PR description.

## Logging

- Format `[AREA][Action] what happened: key=value, …`, e.g.
  `[REFERRAL][Respond] referral answered: referralId=12, status=ACCEPTED`.
- INFO for a completed write and routine rejections (401/404/422). WARN for refused actions (403),
  lockouts, rate limits, races, config gaps met at runtime. ERROR for 5xx, unreachable dependencies,
  undeliverable messages, failed audit writes, data the code can't read.
- Log in the owning service after the save, once per flow step. Don't log reads, request bodies or
  query strings.
- Lines carry ids, codes, statuses and counts only: never names, contacts, ID or CREAW numbers, notes,
  amounts, file URLs, tokens or codes.

## Contract fidelity

- Match paths, methods, field names, casing, status codes and `errorCode`s exactly.
- Envelope `{ resultCode, success, message, data }`; failures add `errorCode` and `errors`. `data` is
  always present (`null` on errors). `message` is safe to show users.
- JSON is camelCase; the earlier admin routes and some portal record routes are `snake_case`. The
  contract says which.
- Timestamps ISO-8601 UTC with `Z`; dates `YYYY-MM-DD`; business periods in Africa/Nairobi time.
- A route change updates the contract doc **and** the Postman collection in the same PR.

## Naming and style

- Classes are nouns, methods verbs (`ReferralQueryService.listReferrals`).
- A public method never exposes a less visible type.
- Clean and simple: before adding a class, flag or option, check it's needed now. No dead code, no
  duplicated helpers. Use `ValidationException.field(...)`/`.duplicate(...)`.
- Javadoc explains behaviour and safeguards, not task history.

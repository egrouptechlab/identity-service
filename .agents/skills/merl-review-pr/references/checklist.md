# MERL review checklist

Each item says what to look for and why it matters here. Severity is the default; a finding without a
reproducible failure scenario drops to INFORMATIONAL.

## Contents

- Pass 1, CRITICAL: Safety and privacy · Authorization · Audit · Transactions and side effects ·
  Data and schema · Client contracts · Idempotency and concurrency · Module boundaries · Input trust
- Pass 2, INFORMATIONAL: Conventions · Logging · Performance · Tests · Docs and artefacts · Readability
- Severity · Suppressions

## Pass 1: CRITICAL

### Safety and privacy

- **VAWG exposure.** Any response, list, count, export, log line, message or channel label that lets
  someone infer a person is in VAWG, unless the caller holds the VAWG code for that pillar. Watch
  pillar-wide lists that join enrolments, "referred from" fields, counts small enough to identify
  someone, and neutral labels that aren't neutral.
- **Contacts and IDs.** Another person's phone, email or ID number returned unmasked
  (`Masking.maskPhone/maskEmail/maskIdNumber`), or accepted back masked (must be 422).
- **Secrets.** Passwords, `password_hash`, OTP/reset codes, tokens or caller tokens in a response
  (outside the token responses), a log, an audit payload, an exception message or a test fixture
  that's committed.
- **Account existence.** A response or its timing that differs for known and unknown users.
- **Outbound messages and channel screens.** Text that reveals programme details on a shared phone.

### Authorization

- A new route with no `RoutePermissionManager` rule, or a rule placed after a broader one that matches
  first.
- A route naming a pillar that doesn't check the code for that pillar.
- A service reading rows without narrowing to `PermissionEvaluator.findPillarsWith(code)`: the classic
  leak is a list or a by-id read that forgot the pillar filter.
- Another pillar's row returning 403 (reveals it exists) instead of 404.
- Safeguards dropped: granting more than you hold (`coversAccessOf`), changing your own access,
  editing a system role, the same person as maker and checker.
- A new permission code without a seed, a `docs/sql/` script and a role-matrix decision.

### Audit

- A write path with no audit row: entity missing `@EntityListeners(AuditEntityListener.class)`, a
  bulk JPQL `UPDATE`/`DELETE` that bypasses the listener, a native insert.
- `@Auditable` missing, or `payloadIndex` pointing at credentials.
- `endpoint` stored as a concrete path with ids instead of the route template.
- An audit write that isn't in the same transaction as the change.

### Transactions and side effects

- A write split across more than one transaction (the row commits, its stage event or audit doesn't).
- `@Transactional` on a private or self-invoked method (Spring ignores it).
- A message sent or an external call made before commit (must be `…AfterCommit` or after the
  transaction).
- A Redis side effect outside the transaction that should roll back with it.
- Lazy loading outside the service (Open Session in View is off) → `LazyInitializationException`.

### Data and schema

- Entity fields that don't match `docs/creaw.sql` (name, type), or a column added in code with no
  `creaw.sql` change **and** `docs/sql/` script: Hibernate `validate` will stop startup on deploy.
- A script that isn't re-runnable where it could be, or that rewrites existing rows without saying how
  it treats soft-deleted and inactive ones.
- A stored enum value removed or renamed while rows still hold it.
- Hard deletes; reads that include soft-deleted or inactive rows by mistake.
- Business periods computed in UTC instead of Africa/Nairobi; date-only values shifted by timezone.

### Client contracts

- A non-additive change to a route the portal, field app or channels service uses: renamed or removed
  field, changed casing, new required field, changed status code or `errorCode`, changed list
  pagination or filter names.
- Field app: a change older app versions can't survive (they replay offline items for weeks; no
  version gate exists).
- Channels service: VAWG data or non-neutral labels in a `/channel/*` response; a shape change not
  additive.
- Envelope broken: `data` missing, `errorCode`/`errors` on success, an unsafe `message`.

### Idempotency and concurrency

- A field-app create that doesn't honour `clientId` replays (a replay must return the existing row and
  record nothing new).
- Check-then-insert on a unique key without handling the race (`DataIntegrityViolationException` →
  the contract's error, logged at WARN).
- Counters or sequence numbers (`visitNo`, `sessionNo`) computed with a read-then-write race.
- Shared mutable state in a singleton bean.

### Module boundaries

- A repository or entity used outside its module; a SQL query reading another module's table
  (no test catches either).
- A tier violation or a new cycle; a tier-4 module calling another tier-4 module.

### Input trust

- JPQL or native SQL built by string concatenation with request values.
- Missing `@Valid` on a body or nested object; unbounded strings or lists; `pageSize` not capped.
- Raw JSON parsing or hand-written field allowlists instead of DTO binding.
- Trusting an id from the body that should come from the path, the token or the caller token.

## Pass 2: INFORMATIONAL

### Conventions

- Business rules in a controller or mapper instead of the service.
- DTOs built inline in services; nested holder classes; single-implementation interfaces.
- A service grown past one job; a lifecycle not split by step.
- `Instant.now()` instead of the injected `Clock`.
- A new tunable hard-coded instead of a `merl.*` property; a Redis key built outside `RedisKeys`.
- Value modelled the wrong way (table vs enum vs config list).
- PATCH semantics broken (`null` must leave unchanged, `""` clears optional text).

### Logging

- A write with no `[AREA][Action]` INFO line, or a log line on a read.
- Wrong level (403 at INFO, routine 404 at WARN, a 5xx at WARN).
- Personal data in a log line: names, contacts, ID or CREAW numbers, notes, amounts, URLs.

### Performance

- N+1: loading related rows per item in a loop (documents, attendees, names). Use one query per page.
- Loading whole tables to count or filter in memory; counts done by loading rows instead of SQL.
- Missing index for a new filter or join on a large table (`audit_logs`, `participant_stage_event`,
  `activity_attendance`).

### Tests

- A rule in the spec with no test asserting it (Step 3b catches the CRITICAL case).
- Tests that pass whatever the code does: asserting only status 200, mocking the thing under test,
  verifying a call happened but not its arguments.
- No test for the refusal paths (another pillar, missing code, invalid input).
- No `RoutePermissionManagerTest` case for a new route.
- The PR doesn't say which behaviour the suite can't prove (JPQL, scripts, audit rows, rollback).

### Docs and artefacts

- Contract docs, Postman requests, README env table, role matrix, plan/architecture not updated where
  the Ripple table says they should be.
- Spec status line not updated to `IMPLEMENTED — PR #n`.

### Readability

- Names that don't say what the thing is or does; methods that don't read top to bottom.
- Dead code, commented-out code, duplicated helpers, needless flags or options.
- Javadoc narrating history instead of behaviour and safeguards.

## Severity

| CRITICAL | INFORMATIONAL |
|---|---|
| A real user, survivor, client or report could be harmed, or data lost or corrupted, with a scenario you can state | Makes the code harder to maintain, slower, or less clear, without a concrete failure |

## Suppressions: don't flag these

- Formatting that matches the surrounding code.
- `snake_case` on routes the contract defines as `snake_case`.
- Missing Testcontainers/H2 tests: the suite is Mockito-only by decision (2026-10-27). Flag missing
  *disclosure* of what's unproven, not the absence of database tests.
- No backend CSV export: decided; the portal builds exports.
- No Kafka: decided.
- Lookups living in their using module (donors in `projects`, institutions in `people`): by design.

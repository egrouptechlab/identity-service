# Onboarding backend review checklist

Each item says what to look for and why it matters here. Severity is the default; a finding without
a reproducible failure scenario drops to INFORMATIONAL.

## Contents

- Pass 1, CRITICAL: Money · Permissions and separation of duties · Protected data · Writes ·
  Schema and contract fidelity · Transactions and concurrency · Input trust
- Pass 2, INFORMATIONAL: Conventions and module boundaries · Performance · Tests · Docs and
  artefacts · Readability
- Severity · Suppressions

## Pass 1: CRITICAL

### Money

- An amount held as `double`/`float`, or parsed with `Double.parseDouble`; arithmetic with `+`/`*`
  on a `BigDecimal` amount outside a documented rule the service itself owns.
- A fee, limit or route **computed in this service** instead of read from the owning service (the
  spec's "the service calculates fees" rule), or a `totals` figure summed from a page instead of a
  separate filtered count.
- A response serialising money as a JSON number instead of a string; accepting a fraction, comma or
  scientific-notation string where Jackson's strict deserialization should already reject it (if it
  didn't, that's the finding).

### Permissions and separation of duties

- A route without `@PreAuthorize` (or the resolved-authority check it depends on) matching the
  spec's exact code; a check happening after a repository call instead of before.
- The wrong code (a view code gating a write; a missing code so a role the spec grants it to can't
  call the route).
- Maker-checker gaps: the KYB creator can approve their own merchant; the acting user id taken from
  the request body instead of the session/token.
- A permission check present on the controller but bypassable by calling the service directly from
  another path.

### Protected data

- A raw phone, ID number or account number logged, put in a URL/query string, or held past where
  the spec says it should be masked.
- `*_hash`, `*_enc`, client secrets or credentials in a response DTO, log line, test fixture, or
  audit payload, outside the one-time secret display (ONB-10 create/rotate).
- A one-time secret that can be returned again on a later read (only the create/rotate response may
  carry it; `GET` never does).
- Real merchant or customer data in a test fixture, seed script, or PR/issue comment.

### Writes

- An `Idempotency-Key`, an `updated_at` request field or a version check (409 `STALE_VERSION`)
  added back: they were removed on purpose (`psp-platform` rule 5) — flag it.
- Two writes that can genuinely clash on one row (a KYB decision, a document review) without a
  row lock (`lockActiveById`, `lockKyb`).
- A required reason field accepted blank or unvalidated after trimming.
- A hand-rolled `audit_log` insert instead of the `@Auditable`/`AuditAspect` pattern (or its
  confirmed replacement), especially one written in a separate transaction from the business write.

### Schema and contract fidelity

- A query or entity field that doesn't match a real column in `identity.sql`; a column the spec
  needs that doesn't exist yet, used anyway without a migration in the diff.
- A response field name, casing, or status/error-code value that doesn't match the spec's JSON
  example exactly — this repo's spec *is* the contract; a mismatch breaks the portal frontend
  silently.
- A query missing `is_deleted = 0` (or the ORM filter is missing it) so a soft-deleted row leaks
  into a response.
- `ORDER BY`/`sort` built from an unvalidated client string instead of an allow-listed field.

### Transactions and concurrency

- A multi-step write (e.g. KYB approval setting both KYB and organisation status) not inside one
  `@Transactional` boundary, so a partial failure leaves inconsistent state.
- A check-then-insert race relying on an application-level check alone where a unique constraint
  exists and should be relied on (catch the constraint violation, don't just pre-check).
- Blocking I/O (an HTTP call to another service) inside a transaction that should have committed
  first, holding a lock longer than needed.

### Input trust

- An id or acting-user value taken from the request body when the session/path should supply it.
- A DTO field not validated (`@Valid`/Jakarta Validation annotations missing) for a rule the spec
  states as a format (`^[A-Z][A-Z0-9]{2,7}$`, length, range).
- Unbounded `pageSize` or `search` length; a page size not clamped to the spec's 1–100.

## Pass 2: INFORMATIONAL

### Conventions and module boundaries

- A new class outside any tier in `ModuleBoundariesTest` (or its successor), or a cross-module
  dependency the test doesn't yet forbid but the established pattern would.
- Logic that belongs in the service (a rule) sitting in the controller, or a repository query
  built in the controller.
- MERL code extended for an onboarding need; a drive-by refactor outside the spec.

### Performance

- An N+1 query where a join or batch fetch would do (loading each person for a merchant list one at
  a time).
- Loading a whole table to filter in memory where the spec names an indexed filter.

### Tests

- A rule in the spec with no test (Step 3b catches the critical ones).
- A test that passes whatever the code does (asserting only HTTP status, mocking the method under
  test, not asserting the response body).
- No test for a refusal path (no permission, maker-checker, stale edit, duplicate).
- The PR doesn't say what the suite can't prove (a real MySQL constraint, Flyway disabled).

### Docs and artefacts

- The spec document, `references/schema.md`, or `onboarding-checklist.md` not updated where the
  Ripple table says so. Spec status not `IMPLEMENTED — PR #n`.

### Readability

- Names that don't say what a thing is or does; dead or commented-out code; duplicated helpers;
  comments narrating history instead of a non-obvious reason.

## Severity

| CRITICAL | INFORMATIONAL |
|---|---|
| Money or access handled, shown or approved wrongly; data exposed; a write that could happen twice or leave inconsistent state — with a scenario you can state | Slower, harder to maintain, less clear, without a concrete failure |

## Suppressions: don't flag these

- Formatting that matches the surrounding code.
- MERL legacy code the change doesn't touch.
- Flyway being disabled, or migrations applied by hand: decided for now (`application.yml`'s own
  comment says so).
- No repository-layer/`@DataJpaTest` tests existing yet: decided for now (`references/testing.md`);
  flag a rule that genuinely needs one as a gap, not as a missing-test finding on this PR alone.

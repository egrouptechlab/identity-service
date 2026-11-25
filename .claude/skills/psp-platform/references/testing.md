# Testing this backend

JUnit 5 + Mockito + AssertJ (`spring-boot-starter-test`), `spring-security-test`, ArchUnit
(`archunit-junit5`). Mockito runs as a JVM agent (`mockitoAgent`, `build.gradle.kts`), not
self-attach. CI: `./gradlew --no-daemon test`.

## Test shapes

- **Architecture:** `ArchitectureTest` (ArchUnit) fails the build if a class breaks the dependency
  rule in `references/architecture.md`. Don't weaken a rule to make a change pass; move the class.
- **Controller slice:** `@WebMvcTest(controllers = {...})` + `@MockitoBean` services, importing the
  real security config and exception handler, with the session store mocked so a fixed token is
  "signed in" (`SharedWebTest` shows the envelope assertions). Assertions hit
  the envelope path (`jsonPath("$.data...")`, `jsonPath("$.errorCode")`), never the raw body.
  Permission tests set the mocked authority resolver to return (or omit) the code under test and
  assert `status().isForbidden()`.
- **Service layer:** plain Mockito unit tests — mock the repository, assert the rule the service
  enforces (a reused-person lookup, a blocked KYB approval, a refused maker) without a
  database.
- **Module boundaries:** `ModuleBoundariesTest` (ArchUnit) — tiered module dependencies, entities
  and repositories used only inside their own module. Extend it (or add a parallel test) for the
  new package once it's decided (`references/architecture.md`), rather than letting new code sit
  outside any tier.
- **No repository-layer or `@DataJpaTest` tests exist today, and no Testcontainers/H2 dependency is
  declared.** Don't assume one when writing a test — if a rule genuinely needs a real database to
  prove (a unique-constraint violation, a `ck_kyc_document_owner` check), raise the gap rather than
  inventing a test database setup that isn't part of this build.

## Write a test for

- Each row of `references/onboarding-checklist.md` — the service-layer rule and, where it changes
  the response, the controller-slice assertion for the status/errorCode.
- Permission both ways: the holder can call the route; a caller without the code gets 403
  `FORBIDDEN` before any repository call.
- Maker-checker (`KYB_MAKER_CHECKER`): the service that wrote `MERCHANT_CREATED` is refused even
  holding `psp.kyb.approve`.
- Money: a fractional/comma/scientific-notation string is rejected (this should come from Jackson's
  strict deserialization — write one test confirming it fires for a new endpoint, don't re-derive
  the check in a custom validator).
- Masking: a response DTO never serialises `*_hash`, `*_enc`, or a client secret outside the
  one-time creation/rotation response.
- Audit: the service call results in exactly one `audit_log` row (or, if `@Auditable`/`AuditAspect`
  is reused, that the annotation and its `payloadIndex` point at the right argument) and a failed
  call writes none.

## What these tests cannot prove

- That the real portal frontend's expectations match the response shape — only a live call from
  that repo (or a saved fixture compared byte-for-byte against the spec's JSON examples) shows it.
- Behaviour against a real MySQL (uniqueness, cascades, the `ck_kyc_document_owner`/
  `ck_kyc_check_subject` checks) — these are schema-level guarantees untested by a Mockito-backed
  service test. Say so in the PR when a rule depends on one.
- Flyway migration correctness — Flyway is disabled; a migration script is reviewed by reading it,
  not by a test run, until it's turned on.

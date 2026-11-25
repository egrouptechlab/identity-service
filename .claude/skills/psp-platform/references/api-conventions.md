# API conventions: the contract every route follows

Full text: spec → *Conventions*. This is the lookup version; read the spec for the "why".

## Envelope

```json
{ "resultCode": 200, "success": true, "message": "OK", "data": {} }
```

One `ApiResponse<T>` record; `success = resultCode < 400`. A failure adds `errorCode` and, for field
problems, `errors: [{ field, message }]` with the dotted body path (`people.0.email`). One
`@RestControllerAdvice` maps every exception to this shape — a controller never builds an error
response by hand.

| Status | `errorCode` | When |
|---|---|---|
| 200/201 | — | OK / created |
| 401 | — | Missing/expired/revoked token |
| 403 | `FORBIDDEN` | Missing permission |
| 403 | `KYB_MAKER_CHECKER` | The approver captured this merchant |
| 404 | — | Not found |
| 422 | `VALIDATION` | `MethodArgumentNotValidException` → dotted field paths |
| 422 | `DUPLICATE` | A unique key exists |
| 422 | `UNKNOWN_FIELD` | An unrecognised body key |
| 422 | feature codes | `KYB_BLOCKED`, `FEATURE_NOT_ALLOWED`, `SERVICE_NOT_SYNCED`, `FEE_PLAN_OVERLAP`, `NOT_VERIFIED`, `MERCHANT_NOT_ACTIVE`, `MERCHANT_ROLE_ONLY`, `LIVE_NOT_ALLOWED` — business rules, listed per route in `references/onboarding-checklist.md` |

## Records

- JSON keys are the owning table's column names, `snake_case` (Jackson `SNAKE_CASE` naming
  strategy), plus read-only display fields the service joins in (`owner_name`, `uploaded_by`).
  Writing a display field → 422 `UNKNOWN_FIELD` (`fail-on-unknown-properties=true`).
- `Instant` → ISO-8601 UTC with `Z`; `LocalDate` → `YYYY-MM-DD`.
- `is_deleted = 1` rows never appear in a response, ever — filter at the repository query, not after.
- Money is `BigDecimal`, serialised as a plain decimal string, never a JSON number.
- Strict deserialization catches fraction/comma/scientific-notation money, boolean-as-string,
  number-as-enum automatically (`application.yml` → `spring.jackson.deserialization`); don't
  re-implement these checks in a validator.

## Retries and concurrent edits

Decided 2026-11-24, to keep the code simple for the engineers who maintain it: **no idempotency
keys and no optimistic locking.** Don't add an `Idempotency-Key` header, an `updated_at` request
field, a version check or a 409 `STALE_VERSION`. A controller calls its service and returns
`ApiResponses.ok(...)` / `ApiResponses.created(...)`; a retried write simply runs again, and the
last save wins. Where two writes could genuinely clash (KYB decision, document review), lock the
row in the repository (`lockActiveById`, `lockKyb`) instead. Records still return `updated_at`;
the service sets it to `DbTime.now(clock)` on every change.

## Permissions

`@PreAuthorize("hasAuthority('psp.merchant.edit')")` per route, matching the spec's Notes column
exactly. The codes are platform-wide (`permission`/`role`/`role_permission` in `identity.sql`); this
service checks them, it doesn't define which role holds which — that's a platform/role-management
concern, raise it rather than deciding it here.

## Secrets and passwords

**Decided 2026-11-18: bcrypt, not the spec's "argon2id" wording.** Every secret this service
hashes — `user_account.password_hash`/`pin_hash`, `api_client.client_secret_hash`/
`client_key_hash`, and the pending `previous_secret_hash` column — uses bcrypt (Spring Security's
`BCryptPasswordEncoder`). Treat every `argon2id` mention still found in the spec document or an
older note as superseded by this decision; don't mix algorithms across tables or add a new secret
column that hashes with anything else without raising it first.

## Authentication: this service is the platform's Central Authentication

**Decided 2026-11-18.** This service doesn't only check permissions for its own `/merchants/*`
routes — it is the **Central Authentication service for the whole PSP platform**, for both
principal types in `identity.sql`:

- **Users** (`user_account`, any `user_type`: staff, merchant users, and whatever other types the
  schema already anticipates) sign in here and get the opaque bearer session the spec's
  `Authorization: Bearer <token>` header carries.
- **API clients** (`api_client`, ONB-10) authenticate here with `client_id`/`client_secret` (bcrypt
  -verified) to get a token, not just to be administered here.

This means **other services (collection, payout) are now callers of this service's auth**, not just
peers it calls out to — a reversal from treating this repo as "just the identity BFF for
onboarding." What's still open and must be raised, not assumed:

- Whether another service validates a token by calling back here (introspection) or by reading the
  same Redis session store directly, and what that endpoint/contract looks like.
- Whether this expands `references/architecture.md`'s "likely reused MERL auth stack" note into a
  confirmed, scoped-up component, or whether a new token/introspection surface is built fresh.
- Scopes/claims an API client's token carries (its `roles` only, per ONB-10, or something broader
  now that other services will trust it).

Don't design any of the above from guesswork — it's foundation-level work
(`psp-implement/modules/00-foundation.md`), raised there, not invented mid-feature.

## Audit

Every successful write inserts one `audit_log` row in the **same transaction**, with `action` from
the spec's event-name list (`references/onboarding-checklist.md` cites the row per route),
`old_values`/`new_values` as JSON. Implement this as the `@Auditable` AOP aspect the build already
depends on (`AuditAspect`, per `build.gradle.kts`'s AOP starter) — a controller or service method
should never hand-roll an `audit_log` insert next to its business write; that's how a failure path
ends up writing an audit row for nothing.

## What the portal (frontend) assumes, so this service must guarantee

The spec opens by saying the Spring Boot BFF "must return exactly these payloads, so the portal
switches over with no front-end change." Any deviation here — a renamed field, a different error
code, a status value not in the spec's enums — is a breaking change to a repo this one can't see.
Treat the spec's JSON examples as the contract test, not as illustration.

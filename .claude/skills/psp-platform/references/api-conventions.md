# API conventions: the contract every route follows

This is a project reference. Check controllers, DTOs and `SharedWebTest` for the current contract;
the older onboarding spec was removed from this repository.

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
| 401 | — | Missing/expired/revoked token, or a failed sign-in (wrong password, client secret or code) |
| 403 | `FORBIDDEN` | Missing permission |
| 403 | `KYB_MAKER_CHECKER` | The approver captured this merchant |
| 404 | — | Not found |
| 422 | `VALIDATION` | `MethodArgumentNotValidException` → dotted field paths |
| 422 | `DUPLICATE` | A unique key exists |
| 422 | `UNKNOWN_FIELD` | An unrecognised body key |
| 422 | feature codes | `KYB_BLOCKED`, `FEATURE_NOT_ALLOWED`, `SERVICE_NOT_SYNCED`, `FEE_PLAN_OVERLAP`, `NOT_VERIFIED`, `MERCHANT_NOT_ACTIVE`, `MERCHANT_ROLE_ONLY`, `LIVE_NOT_ALLOWED` — business rules, listed per route in `references/onboarding-checklist.md` |

## Records

- JSON keys use Java field names in `camelCase`, including read-only display fields
  (for example, `ownerName` and `uploadedBy`).
  Writing a display field → 422 `UNKNOWN_FIELD` (`fail-on-unknown-properties=true`).
- `Instant` → ISO-8601 UTC with `Z`; `LocalDate` → `YYYY-MM-DD`.
- `is_deleted = 1` rows never appear in a response, ever — filter at the repository query, not after.
- Money is `BigDecimal`, serialised as a plain decimal string, never a JSON number.
- Strict deserialization catches fraction/comma/scientific-notation money, boolean-as-string,
  number-as-enum automatically (`application.yml` → `spring.jackson.deserialization`); don't
  re-implement these checks in a validator.

## Retries and concurrent edits

Writes use `@Transactional`. There is no `Idempotency-Key` header or client-supplied version.
Entities with competing write paths use JPA `@Version` and the manual SQL patch adds their
`version_number` columns. A stale write rolls back and returns 409 with a reload-and-retry message.
Records still return `updatedAt`; the service sets it to `DbTime.now(clock)` on every change.
Do not use explicit repository row locks.

## Permissions

`@PreAuthorize("hasAuthority('psp.merchant.edit')")` on merchant routes that require that code.
The codes are platform-wide (`permission`/`role`/`role_permission` in the identity database); this
service checks them, it doesn't define which role holds which — that's a platform/role-management
concern, raise it rather than deciding it here.

## Secrets and passwords

Passwords and API-client secrets use bcrypt (`BCryptPasswordEncoder`); this covers a merchant
user's generated initial/reset password too, which is never stored or logged as plaintext — only
handed once to `MerchantUserCredentialsNotifier` for delivery. Session tokens and customer
verification codes use SHA-256 for lookup; raw values are sent only to their intended recipient
and are never stored in the corresponding lookup column.

## Authentication: this service is the platform's Central Authentication

**Decided 2026-11-18.** This service doesn't only check permissions for its own `/merchants/*`
routes — it is the **Central Authentication service for the whole PSP platform**, for both
principal types in `identity.sql`:

- **Users** (`user_account`, any `user_type`: staff, merchant users, and whatever other types the
  schema already anticipates) sign in here and get the opaque bearer session the spec's
  `Authorization: Bearer <token>` header carries.
- **API clients** (`api_client`, ONB-10) authenticate here with `client_id`/`client_secret` (bcrypt
  -verified) to get a token, not just to be administered here.

Collection and Payout call this service to validate users and API clients:

- Other services call `POST /identity/auth/validate` and trust the signed grants it returns
  (RS256, 60 s, one audience); they do not read identity's Redis.
- API clients exchange their secret for an access-only token. Validation resolves their current
  merchant-scoped roles; identity enforces the deployment's client environment.

See `README.md` and `docs/process-flows.md` for the implemented flow. Product-specific customer
KYC and product grants remain separate work.

## Audit

Audited merchant writes insert an `audit_log` row in the **same transaction**, with an action from
`AuditAction` (`references/onboarding-checklist.md` records historical merchant rules),
`old_values`/`new_values` as JSON. Implement this as the `@Auditable` AOP aspect the build already
depends on (`AuditAspect`, per `build.gradle.kts`'s AOP starter) — a controller or service method
should never hand-roll an `audit_log` insert next to its business write; that's how a failure path
ends up writing an audit row for nothing.

## What the portal (frontend) assumes, so this service must guarantee

The spec opens by saying the Spring Boot BFF "must return exactly these payloads, so the portal
switches over with no front-end change." Any deviation here — a renamed field, a different error
code, a status value not in the spec's enums — is a breaking change to a repo this one can't see.
Treat the spec's JSON examples as the contract test, not as illustration.

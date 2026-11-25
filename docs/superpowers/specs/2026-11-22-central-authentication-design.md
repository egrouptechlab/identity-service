# Central Authentication: sign-in + introspection

## Intent and why

This service is now the platform's Central Authentication service (decided 2026-11-18): every
`user_account` (eventually `api_client` too) authenticates here, and collection/payout now depend
on it for their own callers, not just the portal's onboarding screens. Foundation part 6 built only
the validating half of that — `HeaderAuthFilter`, `AccessSession`, `RequestAuthorityResolver` (with
`NoAuthorityResolver` as a fail-closed placeholder) — under `com.stride.onboarding.shared.security`.
There is still no way to actually sign in, and no way for another service to turn a bearer token
into the trusted headers it needs. That leaves part 6 undeliverable and blocks collection/payout
from depending on this service, as already decided.

This design closes that gap: user sign-in and an introspection endpoint producing the exact header
contract `stride-collection-service` already documents its proxy as expecting
(`X-User-Id`/`X-User-Roles`/`X-User-Grants`). It borrows the proven shape of two existing modules —
`vsla-identity-service`'s `/auth/validate` introspection endpoint and claims model, and this repo's
own `com.egroup.creawmerl.platform.auth` module's sign-in/session-rotation/lockout shape — rebuilt
fresh under `com.stride.onboarding`, never extending either source's classes. **Neither source
module is touched or deleted.** MERL's auth module stays exactly as it is; this is the first of
several planned borrowings from it, not a one-off.

## Goals

- A `user_account` (any `user_type`) can sign in with **username and password** — looked up by
  `user_account.username` directly, not username-or-email like MERL's `SignInService`. `identity.sql`
  has no email column on `user_account` (email lives on `person`); a username-or-email lookup would
  need a join MERL's simpler `user` table doesn't require. Nullable `username` on some rows (per
  `references/schema.md`) is a real gap for however merchant users end up invited, but it's not this
  design's problem to solve — flagged below, not resolved here.
  The caller receives the opaque bearer session `HeaderAuthFilter` already validates.
- Session issuance borrows MERL's `SessionService` shape: family-based refresh-token rotation with
  grace-period handling for concurrent refreshes, reuse detection that revokes the whole family, and
  `logout`/`logout all devices` — rebuilt against `identity.sql`'s `user_account`, never importing
  `com.egroup.creawmerl.platform.auth.*`.
- A new introspection endpoint lets collection/payout's proxy turn a bearer token into
  `X-User-Id`/`X-User-Roles`/`X-User-Grants`, matching the contract `stride-collection-service`'s
  own flow doc already states.
- `RequestAuthorityResolver` gets a real implementation backed by `role_assignment`, replacing
  `NoAuthorityResolver`. Organisation-scoped grants come back empty until migration
  `V4__role_assignment_organisation.sql` is applied (fail closed, same posture
  `NoAuthorityResolver` already uses) — never guessed.
- `X-User-Grants`'s shape is built now; the signing step (`X-User-Grants-Signed`) is present as an
  explicit, clearly labeled stub — not implemented, not deleted — per your call to include the
  payload but comment out the signing lines.
- Lockout is Redis-only, borrowing `SignInLockout`'s shape — this resolves `references/schema.md`'s
  open question 3 (no `failed_login_attempts`/`locked_until` column needed) rather than leaving it
  open.

## Non-goals (this round)

- **API-client (`client_id`/`client_secret`) credential exchange.** `api_client` has no entity
  under `com.stride.onboarding` yet (ONB-10 hasn't landed); the foundation brief already defers this
  to that brief. `ClientSignInService`'s shape is worth borrowing later, once that entity exists.
- **The OTP step and password-reset-by-code**, even though MERL's `SignInService` has both built.
  Both depend on MERL's `channels.notification.NotificationService` (SMS/email delivery), which is
  a separate module this round doesn't borrow — matching your "for now borrow the auth module"
  scoping. Sign-in this round is a direct username/password → session exchange. Once the
  notification module is borrowed, the OTP challenge step and password-reset flow slot in as a
  fast-follow using the same `SignInLockout`/challenge-key shape.
- Removing or modifying `com.egroup.creawmerl.platform.auth`, or anything else under
  `com.egroup.creawmerl`. Foundation part 8 (MERL removal) stays deferred, untouched by this work.
- Implementing `X-User-Grants-Signed`'s actual signature (key distribution/rotation) — stubbed only.
- Changing `stride-collection-service`, `vsla-identity-service`, or any other repo — this design
  only has to match the contract `stride-collection-service`'s own doc already states.

## Anti-goals

- A sign-in flow that can't eventually extend to every `user_type`, not just staff.
- Any class under `com.stride.onboarding` that imports or extends a `com.egroup.creawmerl` class.
- An introspection endpoint that trusts anything the caller's token itself carries. The token is
  opaque; `X-User-Roles`/`X-User-Grants` are always re-derived from `role_assignment` at
  validate-time, through the same `RequestAuthorityResolver` the request's own filter chain used —
  never cached claims that could go stale.

## A finding worth flagging: the `/auth/*` path is taken

MERL's own `SecurityConfig` has no `securityMatcher` — it's the catch-all chain, and its
`AuthController` already owns `/auth/login`, `/auth/otp/verify`, `/auth/refresh`,
`/auth/client-token`, `/auth/logout`, `/auth/password-reset/*`. Since MERL's auth module isn't
going anywhere, the new sign-in/introspection routes can't reuse `/auth/*` — a second
`@RestController` mapping the same paths would fail at startup with an ambiguous-mapping error.

**My call:** new routes live under `/identity/auth/*` — `login`, `refresh`, `logout`, and the
introspection endpoint at `/identity/auth/validate` (mirroring vsla's name). `identity` signals
"this service acting in its Central Authentication capacity," distinct from both MERL's legacy
`/auth/*` and the onboarding spec's `/merchants/*`. Say so if you'd rather a different prefix.

**Confirmed:** MERL's `AuthController`/`SecurityConfig` stay exactly as they are, live and
unmodified — nothing in this service calls MERL's own `/auth/*` endpoints, so there's no need to
disable them to make room. The two modules simply occupy different paths; this isn't a collision
to resolve, just a prefix to pick.

## Approach

### Wiring: extend the existing scoped chain, not a new pattern

`com.stride.onboarding.shared.security.SecurityConfig` already proves the pattern needed here: an
`@Order(1)` `SecurityFilterChain` with `securityMatcher("/merchants/**")`, so it only ever claims
paths MERL's catch-all chain never will — "no need to touch MERL's file at all," per that class's
own javadoc. This design adds a second `securityMatcher("/identity/**")` chain (or widens the
existing matcher — the builder's call, both work) the same way:

- `permitAll()` on `/identity/auth/login`, `/identity/auth/refresh` (no session exists yet when
  these are called).
- `authenticated()` on `/identity/auth/logout` and `/identity/auth/validate` — both need
  `HeaderAuthFilter` to have already resolved the caller's `AccessSession` from the same bearer
  token, same as every other protected route.

### Introspection reuses the filter chain's own lookup, but not its authorities

vsla's `AuthController.validate()` reads the `Authorization` header a second time inside the
controller and calls its service to re-validate. This design does it more directly for the lookup:
by the time `/identity/auth/validate`'s controller method runs, `HeaderAuthFilter` has *already*
looked the token up in Redis and populated the `SecurityContext` with an `AccessSession`. The
controller reads that `AccessSession` rather than re-parsing the bearer token.

**`X-User-Roles` and `RequestAuthorityResolver`'s authorities are not the same vocabulary — don't
reuse one for the other.** `RequestAuthorityResolver` resolves `role_assignment` →
`role_permission` → `permission.code` (`psp.*` strings, e.g. `psp.merchant.edit`) for this
service's own `@PreAuthorize` checks. `stride-collection-service`'s doc's own example
(`X-User-Roles: ROLE_MERCHANT`) and `X-User-Grants.roleGrants[].role` are *role* codes —
`role_assignment` → `role.code` — a different query the resolver doesn't run today. The
introspection controller does both lookups from the same `AccessSession.principalId`: the existing
resolver for nothing (this endpoint doesn't gate on a permission), and a new, separate
`role_assignment` → `role.code` query for the headers. Confirm the exact `role.code` convention
(`ROLE_MERCHANT`-style) against `stride-collection-service`'s doc before building this, since
shipping the wrong vocabulary breaks collection/payout's own authorization silently and that
contract lives in another repo.

Header shape, matching `stride-collection-service`'s documented table:

```
X-User-Id: <principalId>
X-User-Roles: ROLE_A,ROLE_B
X-User-Grants: {"organisationId": 123, "roleGrants": [{"role": "...", "organisationId": 123}]}
X-User-Grants-Signed: (not sent — stub only, see below)
```

`roleGrants` is modeled on vsla's `RoleGrant` (`role`, `scope`, `groupId`/`accountId`), but scoped
by `organisation_id` from `role_assignment` instead of group/account — empty until migration V4 is
applied, per the Goals section.

### Session issuance: borrow `SessionService`'s rotation shape, not its code

Rebuild `SessionService`'s family/rotation/reuse-detection logic fresh, keyed by `AccessSession`'s
existing `(principalType, principalId, familyId)` shape instead of MERL's separate
`(userId, clientId)` fields — `principalType = USER` for everything this round builds.
`RedisKeys` needs the same additions MERL's has: `refreshSession`, `rotatedRefresh`, `refreshLock`,
`spentRefresh`, `userFamilies` (challenge-related keys wait for the OTP fast-follow).
`RotatedPairCipher`'s encrypt-the-successor-pair trick is worth borrowing as-is in shape — it's what
lets two concurrent refreshes of the same token both get a valid answer during the grace window.

**All of these new keys get a `central-auth:` prefix, not `auth:*`.** The existing
`auth:access:`/`auth:family:` keys (foundation part 6) already share their literal prefix with
MERL's own `RedisKeys` — harmless so far because both are keyed by a token hash or a random UUID,
never a small integer. `userFamilies`, though, is keyed by `user_account.id`, a small auto-increment
integer from a table with its own sequence, separate from MERL's `user.id`. Reusing `auth:user:`
for it would let `auth:user:5` silently merge a MERL staff member's session-family set with an
unrelated `user_account` id 5's, cross-contaminating logout-all-devices and reuse detection — real,
not hypothetical, since MERL's module stays live. Giving every new key this design adds its own
`central-auth:` prefix sidesteps this for good, rather than relying on "today's keys happen to be
high-entropy" to keep holding as more get added later.

`SignInLockout`'s Redis-only shape (no schema change) is the answer to `references/schema.md`'s
open question 3 — borrow it directly.

## What's left to the builder

- New JPA entities under `com.stride.onboarding`: `UserAccount`, `Person`, `Role`, `Permission`,
  `RoleAssignment` — none exist yet (only `Organisation`, `OrganisationProduct`, `KycDocument` do).
  Column names come straight from `references/schema.md` / `identity.sql`.
- `RequestAuthorityResolver`'s real implementation: `role_assignment` → `role_permission` →
  `permission.code`, returning `psp.*` strings; replaces `NoAuthorityResolver` as the
  `@Primary`/sole bean once it exists — don't leave both registered.
- `com.stride.onboarding.auth` package: `AuthController` (`login`/`refresh`/`logout`/`validate`
  under `/identity/auth/*`), a `SignInService`-equivalent (password check only, no challenge step
  this round), the rebuilt `SessionService`, `SignInLockout`, `RotatedPairCipher`, and the DTOs
  (`LoginRequestDto`, `RefreshTokenRequestDto`, `TokenPairResponseDto`, grants/claims DTOs).
- `SecurityConfig` changes per the Approach section above.
- Password hashing: `BCryptPasswordEncoder` bean (MERL already has one; this module needs its own
  under `com.stride.onboarding`, same algorithm, per the platform's bcrypt rule).
- Tests: service-layer only, per your existing testing scope — `SessionService`-equivalent's
  rotation/grace/reuse-detection logic and the lockout logic are exactly the kind of business logic
  worth covering; skip controller/slice tests.

## Open items to raise, not resolve here

- Whether `/identity/auth/validate` should be restricted at the network level to the proxy only
  (collection's own doc treats this as Nginx's job, not an application-level secret) — a deployment
  concern, flagging it so it isn't silently assumed either way.
- Exact `psp.*` permission codes a freshly-signed-in user's session should carry before any role is
  assigned — not this design's problem to solve, but worth confirming `role_assignment` has seed
  data before this is demoed end to end.
- How a merchant `user_account` with no `username` set is meant to sign in at all (invited by email,
  presumably) — surfaced by the login-identifier decision above, not something to guess here.

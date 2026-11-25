# Module brief 01: `auth` + `usermanagement` + `audit` (Task 01)

**Package ownership.** `platform.auth`, `platform.usermanagement`, `platform.security`, `platform.audit` (write infrastructure in `platform.audit.write`) and `channels.notification`.

Plan phases 0 and 1. Sources: `docs/backend-task-01-identity-access.md` (all of it, §8 is the acceptance list), the portal contract's *Authentication*, *Admin*, *Audit log* and *Data models* sections, and the mobile contract's *Authentication* section.

## Goal

Implement Task 01 in full:
- sign-in with OTP;
- the token lifecycle;
- `/auth/me` and logout;
- password reset;
- the administration of users, roles and permissions;
- the permission evaluator every later module calls;
- the audit write path.

## Prerequisites (Phase 0)

Each one is its own commit.

1. **Toolchain.** Java 25, Spring Boot 3.5.16, Spring Cloud 2025.0.3, Lombok 1.18.46. *(done: `e295ee6`)*
2. **Package rename** to `com.egroup.creawmerl`, as a separate mechanical commit. *(done: `150c5e6`)*
3. **Database.**
   - Point the service at `creaw_merl_platform`; the database is managed by hand.
   - Keep `docs/creaw.sql` as the canonical fresh-database schema and seed.
   - Provide deliberate operational SQL under `docs/sql/`; do not restore Flyway migrations or baselines.
   - Remove the VSLA models (Account, AccountGroup, Member, Staff, Country, `/accounts`, `/reference-data`, the inbound VSLA Kafka handlers, jjwt).

   *(historical phase completed: `e96233a`.)* Apply the canonical SQL by hand; current operational changes are tracked under `docs/sql/`.
4. **Envelope and errors.**
   - Add `errorCode` and `errors` to `ResponseDto`.
   - Map exceptions to 401, 403, 404, 410, 422, 423 and 429 exactly as the portal contract defines them, and use 5xx for outages.
   - Strict JSON: unknown fields → 422.

   *(done: `46d4b68`.)* Shared code is now in `com.egroup.creawmerl.shared` (see the skill's layout):
   - `shared.exception`: `ErrorCode` and the `ApiException` family (`UnauthorizedException`, `ForbiddenException`, `NotFoundException`, `GoneException`, `ValidationException`, `LockedException`, `RateLimitedException`, `ServiceUnavailableException`).
   - `shared.dto`: `ResponseDto`, `PaginatedResponseDto`, `FieldErrorDto`; `shared.web`: `ResponseUtils.ok`/`created`; `platform.security.config.SecurityConfig` (401/403 from security).

   401, 410 and 423 carry no `errorCode`, because the contract lists none for them.

## Decisions after review (2026-10-25)

- **Rate limiting deferred.** No general per-IP or per-email limits for now, despite Task 01 §4.1. The lockout and the resend cooldown stay. When it returns, use a `@RateLimited` annotation in `shared`.
- **Admin limits.** Disabling, revoking and changing sign-in details are capped at the caller's own access, as granting and reactivating are. The check is `PermissionEvaluator.coversAccessOf`, called before the change is applied.
- **ID numbers** are masked like phones and emails: `Masking.maskIdNumber`.

## Phase 1 status (2026-10-25)

Built and committed on `task-01-identity`:
- `2eba130`: the audit write path;
- `61b2b2a`: the evaluator;
- `1d366a1`: auth and communication;
- `b30e048`: admin;
- `d76ebcf`: `GET /audit-logs`.

All of §8 has tests on H2 with FakeRedis. Still open:
- running the tests on real MySQL and Redis;
- a real SMS/email provider adapter;
- the decisions under "Raise these".

## Routes

The portal and the field app use the same routes.

- `POST /auth/login`, `/auth/otp/verify`, `/auth/otp/resend`, `/auth/refresh`, `/auth/logout`; `GET /auth/me`
- `POST /auth/password-reset/request`, `/verify`, `/confirm`
- `/admin/users`, including `catalog=access`, and `catalog=pillars`; `/admin/role-assignments`
- `/admin/roles`, including `:id?include=permissions`
- `/admin/permissions`, including `catalog=matrix`; `/admin/permission-grants`
- `GET /audit-logs`, if time allows; otherwise in the next module

## Decided design

| Concern | Design |
| --- | --- |
| Tokens | Opaque random tokens in Redis, not JWT. `TokenPair = { token, expireAt, refreshToken, refreshExpireAt }`. Access tokens last 30 min. Refresh tokens last 7 days from the original sign-in, and rotation does **not** extend that |
| Sign-in challenge | Redis `auth:challenge:<challengeId>` → `{ userId, codeHash, wrongCount }`, with a 10 min TTL. A wrong code → 403. The fifth wrong code, or expiry → 410. A resend replaces the code and resets the TTL and the count. Resend is rate-limited |
| Lockout | Redis `auth:fail:<hash(lower(username))>`. Five failures lock sign-in for 15 min (423). Unknown usernames are counted the same way. A successful reset clears the lock |
| Sessions | `auth:access:<hash>` and `auth:refresh:<hash>` → `{ userId, familyId, originalExpiry }`. `auth:user:<userId>` holds the user's set of session families |
| Rotation | For 10 s after a refresh, `auth:rotated:<oldHash>` returns the same successor pair. Reuse after that revokes every family of the user and returns 401. `/auth/refresh` returns 401 only for a bad refresh token; other failures use 429 or 5xx |
| Logout | Always 200 for a valid request. It must accept tokens never used for anything else |
| `/auth/me` | Returns `{ user, grants, roles }`. The `user` row is `snake_case`, without `password_hash`, and includes `title`, `offline_saving_allowed` and `password_change_required`. Every grant is `{ permissionCode, pillarId: null }`. Grants are resolved from active `user_role → role → role_permission → permission` rows on **every request**. No grants → 403 |
| Password reset | Redis `auth:reset:<hash(lower(email))>`: 30 min, single use, five attempts. The response is the same for unknown emails. Confirm revalidates and consumes the code in one atomic step, then revokes every session and challenge of the user. Policy: at least 10 characters, with upper case, lower case, a digit and a symbol. Errors: `PASSWORD_TOO_WEAK` and `PASSWORD_REUSED`, comparing only against the current hash |
| Code delivery | `NotificationService.sendOtp(OtpMessage)` (sync, 503 on failure) and `sendOtpAfterCommit` (reset and invitation, failures counted). **No Kafka** (decided 2026-10-25). Until an SMS/email provider is chosen, `UnconfiguredNotificationService` reports every send as failed, so sign-in answers 503 outside tests. A delivery failure is never a fake success |
| Authorization | Global HTTP CRUD gates run before MVC: `GET`/`HEAD` → `READ`, `POST` → `WRITE`, `PUT`/`PATCH` → `UPDATE`, `DELETE` → `DELETE`; PATCH soft-delete also requires `DELETE`. Only these four codes are effective; pillar ids are assignment metadata or domain inputs, not access scopes. |
| Permission evaluator | `platform.usermanagement.service.access.PermissionEvaluator` resolves global grants once per request and enforces self-escalation, self-disable, self-revocation and maker-checker safeguards. It has no per-pillar authorization API. |
| Admin rules | See `docs/auth-and-permissions.md`: 11 organisational roles plus the all-pillar `SYSTEM_SUPER_ADMIN` platform role. Super admin holds every catalogue permission and manages other bundles/admins; its own bundle/assignments remain bootstrap-only. Ordinary IT retains narrow `ACCESS_MANAGE` delegation without domain access. Separate staff service eligibility, coverage, maker-checker and self-disable safeguards remain. Codes are immutable/unique ignoring case; duplicate assignments return 422 |
| User creation | No default password; an unusable random hash fills the NOT NULL `password_hash`. **Status `INVITED`** (decided 2026-10-25). The new user gets a one-time set-password code through the reset flow. The reset flow accepts `INVITED` users, and a successful confirm sets them `ACTIVE`. Login rejects `INVITED` like any other inactive account |
| Seed | The effective permission catalogue contains only `READ`, `WRITE`, `UPDATE` and `DELETE`, upserted by `code`. No production role-permission matrix; the demo matrix goes only in the dev seed |

## Decisions taken in session (2026-10-25)

- **Testcontainers are set aside for now** (no Docker on the dev machine). Test with Mockito, MockMvc slices and an in-memory Redis fake. List the §8 criteria that still need verifying against real MySQL and Redis.
- **Work branch** `task-01-identity`.
- **Known gaps to report:**
  - `docker/Dockerfile` still uses an OpenJDK 21 base image, which can't run a Java 25 jar.
  - `docker/stack.*.env` are committed with what look like real credentials.

## Done when

- Every acceptance criterion in Task 01 §8 has a passing test.
- Criteria that depend on external choices not yet made (the SMS or email provider, the first administrator) have a tested integration point using a fake, and are listed as open.
- `./gradlew build` is green.
- No secret appears in any response, audit row, published message or log line the tests capture.

## Raise these; don't decide them alone

- the SMS or email provider, and the message templates;
- how the first administrator is created;
- the initial role-permission matrix;
- which channel delivers codes when a user has both a phone and an email;
- where password history would be stored.

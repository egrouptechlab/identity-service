# #5: Serve the channels service through a private channel API

**Status:** IMPLEMENTED — PR #11
**Issue:** https://github.com/egrouptechlab/creaw-merl-backend-service/issues/5
**Branch:** `feature/5-channel-api`
**Type:** feature
**Pillars:** VAWG · WEE · SRHR · Leadership. WROS: none (it enrols organisations, not people).

<!-- Status moves to "IMPLEMENTED — PR #{number}" when merl-implement opens the PR.
     The headings below are a fixed contract: merl-implement, merl-review-pr, merl-verify and
     merl-sdlc find content by their exact text. Fill them; never rename, reorder or remove one.
     Write "N/A because …" where a section doesn't apply. -->

## Summary

The backend gets four private routes under `/api/v1/channel`. The channels service uses them to identify a
caller, fetch that caller's programmes and sessions, fetch reference data, and save a finished flow through
the existing `FeedbackService.submit`. Third parties sign in through a new `POST /auth/client-token` with a
client key and secret (no OTP) and get the same `TokenPair` as a staff sign-in; only a client session can
reach `/channel`, and the routes are blocked at the proxy. Each listed item carries its full descriptive fields and status plus a neutral label
code; the channels service decides what a screen shows (decided by the PM, 2026-11-08).

## Scope

**In:**
- `POST /channel/callers/identify`, `GET /channel/callers/{token}/context`, `GET /channel/reference-data`,
  `POST /channel/feedback`.
- Third-party sign-in: an `api_client` table (owned by `auth`), `POST /auth/client-token` returning a
  `TokenPair`, client sessions marked on `AccessSession`, refresh and logout through the existing routes.
- A `channels-service` user, role and seeded `api_client` row; a new `CHANNEL` area with `CHANNEL_READ` and
  `CHANNEL_WRITE`.
- Caller tokens and per-token ref maps in Redis.
- New read methods in `participants`, `enrolment`, `programmes`, `wee`, `vawg`, `people`, `location`.
- A config label list (`merl.feedback.channel.labels`) with en/sw texts.
- Design §3 turned into the contract; Postman folder; sample-data script.

**Out:**
- The channels service and its menus (creaw-survivor-self-service#1).
- Attendance confirmation over USSD (a later feature; design §1 lists reading programme data back as a non-goal).
- Admin routes to create, rotate and disable API clients: #10. Until then clients are seeded
  and their secrets set by hand-run SQL.
- mTLS (D19 later).
- A daily per-phone limit (removed, following D2).
- Portal screens.

**Backward compatibility:** additive. New routes, codes, a seeded user and role. `FeedbackService.submit`
gains an `operation` argument; it has no callers outside this module yet.

## Current Behaviour

- `FeedbackService.submit(FeedbackSubmissionDto)` (`platform/feedback/service/FeedbackService.java:62-90`)
  takes an already resolved `participantId`, `identifiedBy` and subject. Nothing calls it over HTTP; plan
  §24 says "nothing can submit feedback yet" (`docs/backend-modules-plan.md:605`).
- Its audit payload is argument 0 (`@Auditable(payloadIndex = 0)`, line 62). `AuditWriter` sets `endpoint`
  from the matched route template only (`platform/audit/write/AuditWriter.java:63,105`); `AuditContext` has
  no endpoint field (`platform/audit/write/AuditContext.java`).
- Authentication is a bearer session only (`platform/security/HeaderAuthFilter.java:58-77`); `SecurityConfig`
  registers no other filter (`platform/security/config/SecurityConfig.java:56-74`). Tokens come only from
  `/auth/otp/verify` and `/auth/refresh` (`docs/portal-api-contract.md:306`); both issue a `TokenPair`
  (`docs/portal-api-contract.md:343-349`) through `SessionService.openSession(userId)` and
  `refreshSession` (`platform/auth/service/SessionService.java:61,71`).
- `AccessSession` holds only `userId` and `familyId` (`platform/security/AccessSession.java`), so a session
  can't tell a staff sign-in from a machine client.
- Sign-in limits are Redis counters with a TTL (`redis.increment`, `platform/auth/service/SignInService.java:119,159`)
  and answer `429` through `RateLimitedException`; there's no generic rate limiter.
- `RoutePermissionManager.RULES` has no `/channel` rule (`platform/security/config/RoutePermissionManager.java:55-92`),
  so every `/channel` route is refused today.
- `PermissionArea` has no `CHANNEL` area (`shared/security/PermissionArea.java`).
- `SYSTEM_SUPER_ADMIN` is granted every active permission by a `SELECT` over `permission`
  (`docs/creaw.sql:2925`), so a code alone can't keep a staff account off a route.
- Phone matching normalises to the last 9 digits (`ParticipantFieldService.normalisePhone`,
  `platform/participants/service/participant/ParticipantFieldService.java:161-168`). `participant.phone_number`
  isn't unique (`docs/creaw.sql:271`, index only).
- `participant` has `id_number`, `creaw_id` (unique), `date_of_birth`, `age_bracket`, `ward_id`
  (`docs/creaw.sql:250-264`). `AgeBracket` has `minAge`/`maxAge`; `AGE_15_19` straddles 18
  (`platform/participants/model/AgeBracket.java`).
- `LiveEnrollmentService.findLiveEnrolments(ids)` gives live enrolments, active and not deleted
  (`platform/enrolment/service/LiveEnrollmentService.java:27-50`).
- Attendance is `activity_attendance` by `participant_id` or `group_member_id` (`docs/creaw.sql:726-742`);
  membership is `programme_group_member` with `left_on` (`docs/creaw.sql:878`).
- VAWG sessions hang off the enrolment (`vawg_counselling_sessions.enrollment_id`), the mediation case
  (`vawg_mediation_sessions.mediation_case_id`) and the legal case (`vawg_court_sessions.legal_case_id`)
  (`docs/creaw.sql:551-670`). No VAWG read service exists for other modules.
- `RedisKeys` has only `auth:` keys (`shared/redis/RedisKeys.java`).
- `ErrorCode` must not grow without a contract change (`shared/exception/ErrorCode.java`); this design adds none.

Docs that disagree with decisions already made, fixed here:
- Plan §24: "Nothing is read from `vawg`" and "the per-phone daily limit" (`docs/backend-modules-plan.md:610,613`):
  overruled by D4 and D2.
- Implementation brief: "identification try counters" (`docs/backend-module-implementation.md:113`): overruled by D2.
- Design §6–§7: `rate:feedback` and the daily limit (`docs/participant-feedback-design.md:754,892`): overruled by D2.
- Design §2–§4 and issue #5's acceptance criteria: "only opaque refs with neutral labels" leave the backend:
  changed by the PM on 2026-11-08 (full descriptive fields are sent).

## Expected Behaviour

- A phone on exactly one eligible participant → `IDENTIFIED` with a caller token; several records → `SEVERAL`;
  none, or one participant under the minimum age → `NOT_FOUND`. No names returned.
- An ID or CREAW number matching exactly one eligible participant → `IDENTIFIED`; unknown, several, or under
  age → `NOT_CONFIRMED`.
- The context lists the caller's programmes, groups and recent unrated sessions, trainings and VAWG items.
  Each carries a ref, a neutral `labelCode`, its descriptive fields (names, types, topic, date) and its
  status. Free-text notes, outcomes and other people's names are never sent. The channels service decides
  what each screen shows (PM, 2026-11-08).
- A missing, expired or unknown token → context refused (`404`). Anonymous callers have no token.
- Submit takes the participant from the token; a ref not in that token's map → `422`.
- A third party sends its client key and secret to `POST /auth/client-token` and gets a `TokenPair`, the
  same shape as `/auth/otp/verify`; it refreshes with `/auth/refresh` and calls `/channel/*` with
  `Authorization: Bearer <token>`.
- A staff token on any `/channel` route → `403`; no token → `401`. A client token reaches nothing its role
  doesn't grant.
- The ID number is never stored, logged, put in Redis or in an audit row. The submit audit row keeps the
  resolved submission in full.

## Design

### Placement

- **Routes and orchestration:** `platform.feedback` (tier 5).
  - `FeedbackChannelController`.
  - `CallerTokenService`: issue, read, merge refs.
  - `FeedbackOptionsService`: build the context and reference data, apply labels.
  - `ChannelSubmissionService`: resolve token and refs, call `FeedbackService.submit`.
- **Lower-module reads**, each in the table's owner:
  - `participants` (3): `CallerIdentificationService`.
  - `enrolment` (3): existing `LiveEnrollmentService`.
  - `programmes` (4): `ProgrammeChannelQueryService`.
  - `wee` (4): `TrainingEnrollmentQueryService.findRecentTrainingsOf`.
  - `vawg` (4): `VawgServiceHistoryQueryService`.
  - `people` (2): `PartnerInstitutionService.listActiveFacilities`.
  - `location` (2): county of a ward, and the county list.
- **Authentication:** `platform.auth` (tier 1) owns the new `api_client` table and
  `ClientSignInService`, which checks the secret and opens a session through the existing
  `SessionService`. `HeaderAuthFilter` stays the only authentication filter. It's a common mechanism for
  any third party, not channel-specific: a client's permissions are its user row's roles.

### Routes and Payloads

**Client sign-in** (new section "Third-party clients" in the portal contract's Authentication part):

| Method | Path | Body | `data` | Errors |
|---|---|---|---|---|
| POST | `/auth/client-token` (public) | `{ clientKey, clientSecret }` | `TokenPair` | `403` "The client key or secret is wrong." (same for an unknown key, a wrong secret, an inactive client or an inactive user) · `422` missing field · `429` over the rate limit |

- `clientKey`: required, ≤ 64. `clientSecret`: required, ≤ 256; never logged; the DTO hides it in `toString`.
- `TokenPair` is exactly the `/auth/otp/verify` shape: `{ token, expireAt, refreshToken, refreshExpireAt }`,
  with the same TTLs (`merl.auth.access-token-ttl`, `refresh-token-ttl`).
- `/auth/refresh` and `/auth/logout` work for client sessions unchanged, except that refresh re-checks the
  client is still active (R17).

All channel routes under `/api/v1/channel`, camelCase, normal envelope, with `Authorization: Bearer <token>`
from a client session.

| Method | Path | Code | `data` |
|---|---|---|---|
| POST | `/channel/callers/identify` | `CHANNEL_WRITE` | `IdentifyResult` |
| GET | `/channel/callers/{token}/context` | `CHANNEL_READ` | `CallerContext` |
| GET | `/channel/reference-data` | `CHANNEL_READ` | `ChannelReferenceData` (`ETag`; `If-None-Match` match → `304`, no body) |
| POST | `/channel/feedback` | `CHANNEL_WRITE` | `{ reference, replay }` |

`PUT`, `PATCH`, `DELETE` → `403`.

**Identify:** `{ "channel": "USSD", "phone": "+254712345678", "idNumber": "12345678" }`

| Field | Rule |
|---|---|
| `channel` | Required. `FeedbackChannel` (`USSD`, `WHATSAPP`) |
| `phone` | Required. `ValidationPatterns.PHONE` |
| `idNumber` | Optional, 1–40 characters after trimming. `C-<digits>` is matched on `creaw_id`; anything else is normalised (spaces removed, upper case) and matched on `id_number`. Never logged; the DTO hides it in `toString` |

Response: `{ "result": "IDENTIFIED", "callerToken": "ct_…", "identifiedBy": "PHONE" }`.

- `result`: `IDENTIFIED`, `SEVERAL`, `NOT_FOUND`, `NOT_CONFIRMED`.
- `callerToken` and `identifiedBy` only with `IDENTIFIED`.
- `identifiedBy` is `ID_NUMBER`, except `PHONE` when the matched participant's own phone is the calling phone.

**Context:**

```json
{
  "countyId": 4,
  "programmes": [
    { "ref": "r7KQ2Mx9Pa", "kind": "ENROLMENT", "pillarCode": "WEE", "labelCode": "WEE_PROGRAMME",
      "name": "Women's Economic Empowerment", "typeCode": null, "typeName": null, "status": "ACTIVE" },
    { "ref": "rM93XcL0Qe", "kind": "GROUP", "pillarCode": "SRHR", "labelCode": "GROUP_MENTORSHIP",
      "name": "Kibera Young Mothers Club", "typeCode": "MENTORSHIP", "typeName": "Mentorship", "status": "ACTIVE" }
  ],
  "sessions": [
    { "ref": "rP0L8vT2Ws", "kind": "COUNSELLING_SESSION", "pillarCode": "VAWG", "labelCode": "VAWG_SUPPORT",
      "date": "2026-10-12", "status": "ACTIVE", "serviceType": "INDIVIDUAL", "groupName": null,
      "activityTypeName": null, "topicName": null, "courseName": null, "venue": null },
    { "ref": "rQ4N1bY7Rt", "kind": "ACTIVITY_SESSION", "pillarCode": "SRHR", "labelCode": "GROUP_MENTORSHIP",
      "date": "2026-10-14", "status": "ACTIVE", "serviceType": null, "groupName": "Kibera Young Mothers Club",
      "activityTypeName": "Health club", "topicName": "Contraception choices", "courseName": null, "venue": "…" }
  ],
  "generatedAt": "2026-11-08T08:12:03Z"
}
```

| Field | Source |
|---|---|
| `kind` | `ENROLMENT` / `GROUP`; sessions use the `FeedbackSubject` name |
| `pillarCode` | The item's pillar |
| `labelCode` | The config label (below); neutral text for screens, en/sw in reference data |
| `name`, `typeCode`, `typeName` | Group name and type (type text from the `/references` lists); for an enrolment, the pillar name |
| `status` | Enrolment `enrollment_status`; group: the caller's `programme_group_member.status`; activity session `status`; WEE training `training_status`; counselling, mediation and court sessions their row `status`; legal case `court_status` |
| `date` | Session date; legal case `opened_date`; training `start_date` |
| `serviceType` | Counselling `session_type`, court `session_type`, mediation or legal `case_type` |
| `groupName`, `activityTypeName`, `topicName`, `venue` | Activity sessions |
| `courseName` | WEE trainings (`course_name`, else `institution_name`) |

**Never sent:** `notes`, `content_summary`, `trainer_notes`, `outcome`, `outcome_notes`, `agreement_terms`,
`adjournment_reason`, `respondent_name`, `accused_present`, `court_file_number`, `ob_number`, group
`approval_status` (only approved groups are listed), and counsellor, mediator, advocate, facilitator or
presiding-officer names.

- `programmes`: live enrolments in active pillars (VAWG included), plus groups the caller currently belongs
  to (member active, `left_on` null, group active and approved). At most `context-max-items`.
- `sessions`: attended activity sessions and VAWG counselling, mediation and court sessions dated in the last
  `context-days` (Nairobi dates); WEE trainings ongoing or completed in that window; VAWG legal cases open or
  closed in that window. Items the participant already has an `ACTIVE` rating for are left out. Newest
  first, at most `context-max-items`.
- Unknown or expired token → `404 NOT_FOUND` "This caller isn't known. Identify them again."

**Reference data:**

```json
{
  "counties": [{ "id": 4, "name": "…" }],
  "facilities": [{ "id": 12, "name": "…", "countyId": 4, "type": "HEALTH_FACILITY" }],
  "problemCategories": ["TOO_FAR", "…"],
  "contactReasons": ["MY_PROGRAMME", "…"],
  "callbackTimes": ["MORNING", "AFTERNOON", "EVENING"],
  "answers": { "USEFUL": ["YES", "SOMEWHAT", "NO"] },
  "commentMax": { "USSD": 120, "WHATSAPP": 500 },
  "languages": ["en", "sw"],
  "labels": { "VAWG_SUPPORT": { "en": "Support session", "sw": "…" } }
}
```

`facilities`: active partner institutions whose type isn't in `excluded-institution-types`. `ETag`: a hash of the body.

**Submit:**

```json
{
  "callerToken": "ct_…", "channel": "USSD", "sourceMode": null,
  "sourceRef": "ussd:5b1c…:SESSION_RATING", "reference": "K7Q2MX", "type": "SESSION_RATING",
  "subjectRef": "rP0L8vT2Ws", "programmeRef": null, "partnerInstitutionId": null, "countyId": null,
  "rating": 4, "categoryCode": null, "answers": { "USEFUL": "YES" }, "comment": null,
  "phone": "+254712345678", "safeToCall": false, "callbackTime": null,
  "language": "en", "submittedAt": "2026-11-07T08:13:40Z"
}
```

| Field | Rule |
|---|---|
| `callerToken` | Optional. Present → must be live, else `422` on `callerToken` "This caller session has ended." Absent → `identifiedBy = NONE` |
| `subjectRef` | `SESSION_RATING` only. Must be in the token's ref map, else `422` on `subjectRef` "Choose from the list." Resolves `subjectType`, `subjectId`, `pillarId`, `enrollmentId`, `programmeGroupId` |
| `programmeRef` | `PROGRAMME_FEEDBACK` only. Same lookup rule. Resolves `enrollmentId` or `programmeGroupId`, plus `pillarId` |
| `phone` | Required, `ValidationPatterns.PHONE`. Passed on as `callbackPhone` only when `safeToCall` is true and the type is followed up; otherwise dropped before `submit`, so it never reaches the row or the audit payload |
| everything else | Passed to `FeedbackService.submit` unchanged, which applies #4's R1–R9 |

Response `{ "reference": "K7Q2MX", "replay": false }`. Replayed `sourceRef` → `200`, `replay: true`.
Reference clash → `422 DUPLICATE` on `reference` (#4 R9).

### Data and Schema

Script `docs/sql/2026-11-08-channel-api.sql` (re-runnable: `CREATE TABLE IF NOT EXISTS`,
`INSERT … ON DUPLICATE KEY UPDATE`), and the same in `docs/creaw.sql`.

New table, owned by `platform.auth`:

```sql
CREATE TABLE IF NOT EXISTS `api_client` (
  `id` INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  -- ACTIVE or INACTIVE; an inactive client can't sign in or refresh.
  `status` VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
  `status_description` VARCHAR(255) NULL,
  `is_deleted` BOOLEAN NOT NULL DEFAULT FALSE,
  -- Public identifier the third party sends, e.g. ck_channels_dev.
  `client_key` VARCHAR(64) NOT NULL,
  -- BCrypt hash of the secret; the secret itself is never stored.
  `secret_hash` VARCHAR(255) NOT NULL,
  -- The service account whose roles give the client its permissions; audit rows name it as performed_by.
  `user_id` INT UNSIGNED NOT NULL,
  `name` VARCHAR(120) NOT NULL,
  UNIQUE KEY `ux_api_client_client_key` (`client_key`),
  KEY `ix_api_client_user_id` (`user_id`),
  CONSTRAINT `fk_api_client_user_id` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
```

Seeds:

- `permission`: `CHANNEL_READ`, `CHANNEL_WRITE` (module `CHANNEL`).
- `role`: `CHANNELS_SERVICE`, `is_system_role = 1`, granted both codes.
- `user`: `channels-service`, first name "Channels", last name "Service", no email or phone,
  `password_hash = '!no-login'` (not a BCrypt hash, so `/auth/login` never matches).
- `user_role`: the user holds `CHANNELS_SERVICE` for all pillars.
- `api_client`: `client_key = 'ck_channels'`, name "Channels service", `user_id` = that user,
  `secret_hash = '!unset'` (matches nothing). Per environment, an admin generates a random secret, hashes
  it with BCrypt offline, and runs the documented
  `UPDATE api_client SET secret_hash = '<bcrypt>' WHERE client_key = 'ck_channels'` by hand. The secret
  goes only into the channels service's environment. No real hash is committed.

`SYSTEM_SUPER_ADMIN`'s seed (`creaw.sql:2925`) is an explicit list of codes, so it doesn't pick up the two
codes (found during build). Even if a staff role held them, a `/channel` route also needs a client session (R13).

`AccessSession` becomes `(userId, familyId, clientId)`. `clientId` is `null` for staff. Stored sessions
without it read as staff (`@JsonIgnoreProperties(ignoreUnknown = true)` already set), so no re-login is needed.
The refresh session record carries `clientId` too, so a refreshed pair stays a client session.

Redis, built in `RedisKeys`:

- `channel:caller:<sha256(token)>` → JSON `{ participantId, identifiedBy, refs: { "<ref>": "<KIND>:<id>[:<pillarId>…]" } }`,
  TTL `caller-token-ttl` (24 h). A context call merges new refs in and keeps the original expiry.
- `rate:client-token:<sha256(clientKey)>` → request counter, TTL 1 minute.

Settings:

```yaml
merl:
  auth:
    client-token-max-per-minute: 10         # POST /auth/client-token calls per client key per minute, then 429
  feedback:
    channel:
      minimum-age: 18
      context-days: 60
      context-max-items: 20
      caller-token-ttl: 24h
      excluded-institution-types: []
      labels:                                # en proposed; sw to supply; both signed off by safeguarding
        "[VAWG_PROGRAMME]":        { en: Support,            sw: … }
        "[VAWG_SUPPORT]":          { en: Support session,    sw: … }
        "[WEE_PROGRAMME]":         { en: Business support,   sw: … }
        "[WEE_GROUP]":             { en: Business group,     sw: … }
        "[WEE_SESSION]":           { en: Business training,  sw: … }
        "[WEE_TRAINING]":          { en: Skills training,    sw: … }
        "[SRHR_PROGRAMME]":        { en: Health talks,       sw: … }
        "[SRHR_GROUP]":            { en: Health club,        sw: … }
        "[SRHR_SESSION]":          { en: Health club,        sw: … }
        "[GROUP_YSLA]":            { en: Savings group,      sw: … }
        "[GROUP_MENTORSHIP]":      { en: Mentorship group,   sw: … }
        "[GROUP_MALE_ENGAGEMENT]": { en: Men's group,        sw: … }
        "[LEADERSHIP_PROGRAMME]":  { en: Leadership,         sw: … }
        "[LEADERSHIP_GROUP]":      { en: Leadership group,   sw: … }
        "[LEADERSHIP_SESSION]":    { en: Leadership session, sw: … }
```

How a `labelCode` is chosen:
- A VAWG item is always `VAWG_SUPPORT` (sessions and cases) or `VAWG_PROGRAMME`.
- A group, or a session in a group, uses `GROUP_<typeCode>` when configured, else `<PILLAR>_GROUP` / `<PILLAR>_SESSION`.
- An enrolment uses `<PILLAR>_PROGRAMME`; a training `WEE_TRAINING`.
- Startup fails when a fallback code for VAWG, WEE, SRHR or LEADERSHIP lacks an `en` or `sw` text.

No new backend env var: the client's secret hash lives in `api_client`. The channels service holds
`MERL_CLIENT_KEY` and `MERL_CLIENT_SECRET` in its own environment.

### Business Rules

| # | Rule (one testable sentence) | Service and method |
|---|---|---|
| R1 | Identify by phone counts active, undeleted participants whose normalised phone matches: one eligible → `IDENTIFIED`/`PHONE`; more than one → `SEVERAL`; none, or one under the minimum age → `NOT_FOUND`. | `CallerIdentificationService.byPhone` |
| R2 | Identify with `idNumber` matches `creaw_id` for `C-<digits>`, otherwise the normalised `id_number`: exactly one eligible active participant → `IDENTIFIED`; anything else → `NOT_CONFIRMED`. | `CallerIdentificationService.byIdNumber` |
| R3 | A participant is eligible when their age on today's Nairobi date is at least `minimum-age`, from `date_of_birth`, else from `age_bracket` only when the bracket's `minAge` reaches it; with neither, they aren't eligible. | `CallerIdentificationService` |
| R4 | An ID-number match is recorded as `PHONE` when the participant's own normalised phone is the calling phone, otherwise `ID_NUMBER`. | `CallerIdentificationService.byIdNumber` |
| R5 | `IDENTIFIED` issues a new random token stored as `channel:caller:<hash>` for 24 h; other results issue none. | `CallerTokenService.issue` |
| R6 | The ID number is never logged, stored in Redis, put on a row or audited; identify writes no database row. | `ChannelIdentificationService`, `CallerIdentificationService` |
| R7 | The context for an unknown or expired token → 404. | `CallerTokenService.require` |
| R8 | Context items carry a ref, a configured `labelCode` and the descriptive fields above, including each row's status; no free-text note, outcome or other person's name leaves the backend. | `FeedbackOptionsService.buildContext` |
| R9 | The context lists only the token's own participant's live enrolments, current approved groups, and sessions, trainings and VAWG items from the last 60 days that they haven't rated, at most 20 per list, newest first. | `FeedbackOptionsService.buildContext` |
| R10 | Refs are derived from the token and the item (unguessable without the token, the same on every context fetch) and resolved only from that token's map; a ref from another token, or none, → 422 on the ref field. | `ChannelSubmissionService.submit` |
| R11 | Submit takes `participantId` and `identifiedBy` from the token, or `NONE` with no participant when there's no token, never from the body. | `ChannelSubmissionService.submit` |
| R12 | The calling phone becomes the call-back number only when `safeToCall` is true and the type is followed up; otherwise it never reaches `submit`. | `ChannelSubmissionService.submit` |
| R13 | A `/channel` route is granted only to a client session (`AccessSession.clientId` set) whose user holds the route's code; a staff session → 403, whatever codes it holds. | `RoutePermissionManager` |
| R14 | Each saved channel submission's audit rows have `performed_by` = the service user and `endpoint` = `<channel>/<type>` in kebab case (`ussd/session-rating`). | `FeedbackService.submit`, `AuditWriter` |
| R15 | Reference data lists active facilities whose type isn't excluded, and answers `304` when `If-None-Match` equals its `ETag`. | `ChannelReferenceDataService.referenceData`, `etagOf`; the 304 in `FeedbackChannelController` |
| R16 | `POST /auth/client-token` with the key of an active, undeleted client whose active user's BCrypt secret matches opens a session marked with the client id and returns a `TokenPair`; any other key, secret or status → the same 403. No OTP. | `ClientSignInService.signIn` |
| R17 | Refreshing a client session re-checks that the client and its user are still active; otherwise the family is revoked and refresh → 401. | `SessionService.refreshSession` |
| R18 | More than `client-token-max-per-minute` calls for one client key in a minute → 429 with the seconds to wait; the count includes successful and failed calls. | `ClientSignInService.signIn` |

### Permissions

- New `PermissionArea.CHANNEL(perPillar = false)`; `PermissionCode.CHANNEL_READ`, `CHANNEL_WRITE`.
- `RoutePermissionManager`: a `clientSessionOnly(CHANNEL, "/channel/**")` rule, first in `RULES`. `GET` →
  `CHANNEL_READ`, `POST` → `CHANNEL_WRITE`, and the authentication's `AccessSession` must have a
  `clientId`. Other methods have no code, so they're refused.
- `SecurityConfig`: `/auth/client-token` joins `PUBLIC_MATCHERS`.
- `HeaderAuthFilter` is unchanged: a client token authenticates like any bearer token; its user's roles
  decide what it reaches. The `channels-service` role holds only `CHANNEL_*`, so its token can reach
  `/auth/me`, `/auth/logout` and `/references` (signed-in routes) and nothing else.
- No pillar narrowing on these routes: the token decides the participant. Saved rows keep #4's per-pillar
  reading rules.
- Role matrix: new `CHANNELS_SERVICE` row with only the two codes. No staff role gets them. Disabling the
  user (existing portal route, which revokes its sessions) or setting the `api_client` row `INACTIVE` (by
  SQL until the admin-routes issue) shuts the channel API off; an inactive client's live access token
  still works until it expires (≤ 30 min), and refresh fails at once (R17).

### Audit and Logging

- **Audit:**
  - Identify, context and client sign-in write no rows, so they have no audit (sign-ins are security
    events: logs and metrics, like staff sign-in).
  - Submit: `@Auditable(payloadIndex = 0, endpointIndex = 1)` on `FeedbackService.submit(submission, operation)`.
  - `Auditable` gains `endpointIndex`, `AuditContext` gains `endpoint`, and `AuditWriter` uses it ahead of
    the route template.
  - The payload is the resolved `FeedbackSubmissionDto` (participant id, comment, call-back phone only when
    kept), stored in full. The caller token and the raw request never reach it.
- **Logs:**
  - `[CHANNEL][Identify] caller identify answered: result=IDENTIFIED, identifiedBy=PHONE` (INFO); other results at
    INFO with `result` only.
  - `[CHANNEL][Context] context built: programmes=3, sessions=7` (DEBUG).
  - `[AUTH][ClientToken] client signed in: clientId=3` (INFO).
  - `[AUTH][ClientToken] client sign-in refused` (WARN; with `clientId` only when the key is known, never
    the key or secret).
  - `[AUTH][ClientToken] client sign-in rate limited` (WARN).
  - `[AUTH][Refresh] client refresh refused, client inactive: clientId=3` (WARN).
  - The existing `[FEEDBACK][Submit] …` line.
  - Never phones, ID numbers, tokens, refs, names, comments, or a participant id next to a phone.

### Classes to Add or Change

| Class | Change |
|---|---|
| `shared.security.PermissionArea`, `PermissionCode` | Add `CHANNEL`, `CHANNEL_READ`, `CHANNEL_WRITE` |
| `platform.auth.model.ApiClient`, `repository.ApiClientRepository` | New: the `api_client` entity (base columns, `AuditEntityListener`) |
| `platform.auth.service.ClientSignInService` | New: `signIn(clientKey, clientSecret)`, with the rate limit |
| `platform.auth.service.SessionService` | `openSession(userId, clientId)`; refresh carries `clientId` and re-checks the client (R17) |
| `platform.auth.controller.AuthController`, `dto.ClientTokenRequestDto` | New `POST /auth/client-token` |
| `platform.auth.config.AuthProperties` | `client-token-max-per-minute` |
| `platform.security.AccessSession` | Add `clientId` |
| `platform.security.config.SecurityConfig` | `/auth/client-token` public |
| `platform.security.config.RoutePermissionManager` | `clientSessionOnly` rule (`Rule` and `RequiredPermission` gain a client-session flag) |
| `platform.audit.write.Auditable`, `AuditContext`, `AuditAspect`, `AuditWriter` | `endpointIndex` and endpoint override |
| `shared.redis.RedisKeys` | `channelCaller(tokenHash)`, `clientTokenRate(keyHash)`, plus the Javadoc rows |
| `platform.participants.service.participant.CallerIdentificationService`, `dto.CallerMatchDto`, `dto.CallerMatch` | New: `byPhone`, `byIdNumber`, `findCountyId`. In `service.participant` (built) to reuse `ParticipantFieldService.normalisePhone` |
| `platform.participants.repository.ParticipantRepository` | `findByNormalisedIdNumber`; phone suffix and `creaw_id` lookups already existed |
| `platform.location.service.LocationService` | No change (built): `findWardPlaces` gives a ward's county, `listLocationTree` the counties |
| `platform.programmes.service.ProgrammeChannelQueryService`, `mapper.ProgrammeChannelMapper`, `dto.ChannelGroupDto`, `dto.AttendedSessionDto` | New: `findAttendedSessions`, `findCurrentGroups`; `ProgrammeOptions` gains `groupTypeList` and `findLabel` (second use, so `GroupIntakeService` uses it too) |
| `platform.programmes.repository.ActivitySessionRepository`, `ProgrammeGroupMemberRepository` | `findAttendedBy`, `findCurrentMemberships` |
| `pillars.wee.service.TrainingEnrollmentQueryService`, `mapper.TrainingEnrollmentMapper`, `dto.RecentTrainingDto` | `findRecentTrainings(enrollmentIds, since)` (built: by enrolment ids, which feedback already holds) |
| `pillars.vawg.service.VawgServiceHistoryQueryService`, `mapper.VawgServiceItemMapper`, `dto.VawgServiceItemDto`, `dto.VawgServiceKind` | New: `findRecentServices(enrollmentIds, since)`: kind, id, enrolment, date, status, service type |
| `platform.people.service.PartnerInstitutionService`, `mapper.PartnerInstitutionMapper`, `dto.FacilityOptionDto` | `listActiveFacilities(excludedTypes)` |
| `platform.feedback.service.FeedbackService` | `submit(submission, operation)` |
| `platform.feedback.repository.FeedbackRepository` | `findRatedSubjects(participantId)` |
| `platform.feedback.service.CallerTokenService`, `FeedbackOptionsService`, `ChannelSubmissionService`, `ChannelIdentificationService`, `ChannelReferenceDataService` | New. Identify and reference data got their own services (built), so `FeedbackOptionsService` only builds the context |
| `platform.feedback.mapper.FeedbackChannelMapper` | New: context items, the submission, the receipt, counties |
| `platform.feedback.controller.FeedbackChannelController` | New: the four routes |
| `platform.feedback.config.FeedbackChannelProperties` | New: `merl.feedback.channel.*`, with the label startup check |
| `platform.feedback.dto.*` (`IdentifyCallerRequestDto`, `IdentifyResultDto`, `CallerContextDto`, `CallerSession`, `ChannelRef`, `RatedSubject`, `ChannelProgrammeItemDto`, `ChannelSessionItemDto`, `ChannelCountyDto`, `ChannelReferenceDataDto`, `ChannelFeedbackRequestDto`, `ChannelReceiptDto`), `model.IdentifyResult` | New |

## Safety and Privacy

- **VAWG (accepted risk, PM 2026-11-08):** VAWG service types, statuses and SRHR topics now reach the
  channels service and sit in its Redis context cache for a session. Two rules move to the channels service
  (creaw-survivor-self-service#1 must carry them): screens show VAWG items by `labelCode` text only, and the
  context is never logged or put in the outbox. The D2 risk widens: whoever holds the phone, or knows the ID,
  could be shown more if that service ever renders these fields. Safeguarding sign-off still needed (D4).
- **Not sent at all:** free-text notes, outcomes, agreement terms, respondent and professional names, court
  file and OB numbers (R8).
- **Facility names** come from `partner_institution.name` and can reveal a service (e.g. a recovery centre).
  The safeguarding lead reviews the list and sets `excluded-institution-types` before go-live.
- **ID numbers:** checked and dropped. Never in logs, Redis, rows or audit (R6); the request DTO hides them
  in `toString`.
- **Phones:** never logged. A number that isn't safe to call is dropped before `submit` (R12). Redis keys use
  hashed tokens only.
- **Shared phones:** `SEVERAL` never lists names. A child isn't linked (R3); a phone shared by an adult and a
  child gives `SEVERAL`.
- **Staff access:** staff tokens are refused on `/channel` (R13). The service account can't use
  `/auth/login` (`!no-login`) and holds no staff codes.
- **Client secrets:** stored only as BCrypt hashes in `api_client`; never logged; the request DTO hides the
  secret in `toString`; no real hash is committed. A wrong secret, unknown key or inactive client get the
  same 403, so the route doesn't reveal which keys exist. No lockout (your call), so a leaked key can't be
  used to lock the channels service out; bursts get 429 (R18). The route is reachable only on the private
  network like `/channel`.

## Ripple

| Item | Affected? | What changes / why not |
|---|---|---|
| Portal | No route changes | The `channels-service` user shows in the user list; admins can disable it (kill switch) |
| Field app | No | No `/field` change |
| Channels service | Yes | First consumer: signs in with `/auth/client-token` (`MERL_CLIENT_KEY`, `MERL_CLIENT_SECRET`), refreshes with `/auth/refresh`, sends `Authorization: Bearer`; refs handed back unchanged; must render VAWG items by `labelCode` only and never log or queue the context |
| Reports and dashboards | No figure changes meaning | `/feedback/summary` starts receiving real rows; definitions unchanged |
| Portal contract | Yes, small | Authentication section: "Third-party clients" with `POST /auth/client-token`, and `/auth/refresh` noted as working for client sessions; service role in the role matrix (`docs/auth-and-permissions.md`). The portal itself calls none of it |
| Mobile contract | No | No field change, no new `errorCode` |
| Postman collection | Yes | New folder "24. Channel API" (clean-up becomes "25"); `channelKey` variable; testing reference updated |
| `creaw.sql` + `docs/sql/` | Yes | `api_client` table and seeds; `docs/sql/2026-11-08-channel-api.sql` |
| Permissions and role matrix | Yes | `CHANNEL` area, two codes, `CHANNELS_SERVICE` role |
| `RoutePermissionManager` | Yes | `clientSessionOnly` rule |
| `RedisKeys` | Yes | `channel:caller:`, `rate:client-token:` |
| `merl.*` settings / env vars | Settings only | `merl.auth.client-token-max-per-minute`, `merl.feedback.channel.*`. No backend env var; the per-environment client secret is set by the hand-run `UPDATE` (a different secret for dev and prod) |
| Plan / architecture docs | Yes | Design §3 becomes the contract; design §2–§4 lose "no VAWG detail leaves the backend"; design §6–§7 lose the daily limit and `rate:feedback`; plan §24 (vawg read, full fields, no limit); implementation brief line 113 (no try counters); `docs/deployment.md` (proxy blocks `/api/v1/channel` and `/api/v1/auth/client-token`; how to set a client secret); design §3 and §11 (bearer token from `/auth/client-token` instead of `X-Channel-Key` and `CHANNEL_KEY_HASH`); issue #5's acceptance criterion edited to match |

**Deploy order:** run `docs/sql/2026-11-08-channel-api.sql`, set the `ck_channels` secret hash with the
hand-run `UPDATE`, block `/api/v1/channel` and `/api/v1/auth/client-token` at the proxy, deploy the backend,
then the channels service with `MERL_CLIENT_KEY` and `MERL_CLIENT_SECRET`.

## Test Plan

### Service Tests

| Test (behaviour) | Covers |
|---|---|
| phone on one adult → IDENTIFIED/PHONE; on two records → SEVERAL; on none, one minor, an inactive or deleted record → NOT_FOUND | R1 |
| ID with spaces or lower case matches; `C-…` matches `creaw_id`; unknown, two matches, minor → NOT_CONFIRMED | R2 |
| age from date of birth; bracket 20–24 eligible; 15–19 and no age data not eligible; birthday boundary with a fixed Clock | R3 |
| ID match on the participant's own phone → PHONE, on another phone → ID_NUMBER | R4 |
| IDENTIFIED stores a token with a 24 h TTL; other results store nothing | R5 |
| a captured log and the Redis value hold no ID number | R6 |
| context with an unknown or expired token → 404 | R7 |
| items have their descriptive fields and `status` (enrolment, training, legal case filled from their own columns), and no note, outcome, `respondent_name` or professional name even when the sample rows have them | R8 |
| items older than 60 days, already-rated items, another participant's items and over-cap items are left out; newest first | R9 |
| a ref from another token's map → 422 on subjectRef; a ref resolves to its subject and pillar | R10 |
| `participantId` from the token; no token → NONE; an expired token → 422 on callerToken | R11 |
| not safe to call → the submission passed to submit has no callbackPhone | R12 |
| the endpoint override reaches the audit row; the payload has no token | R14 |
| excluded facility types left out; matching If-None-Match → 304 | R15 |
| startup fails when a fallback label lacks `sw` | labels |
| right key and secret → TokenPair and a session with clientId; wrong secret, unknown key, inactive client, inactive user → the same 403; no OTP challenge is created | R16 |
| refreshing a client session keeps clientId; after the client goes inactive, refresh → 401 and the family is revoked | R17 |
| the 11th call in a minute → 429 with the wait; the counter expires after a minute | R18 |

### Authorization Tests

`RoutePermissionManagerTest`:
- each `/channel` route with a client session (clientId set) and the right code → granted;
- the same route with a staff session holding `CHANNEL_*` (super admin) → refused;
- `PATCH` and `DELETE` on `/channel/**` → refused;
- a client session holding only `CHANNEL_*` on `/feedback` → refused.

`SecurityConfig`: `/auth/client-token` is public (covered by the existing public-matcher test).

### Postman

Folder "24. Channel API", run after `docs/api-testing/postman/channel-samples.sql` (invented participants:
an adult with a unique phone, two sharing a phone, a minor, an adult with only a 15–19 bracket, an adult with
a VAWG counselling session and an SRHR group session, sample rows with notes, outcomes and a respondent name):

- `POST /auth/client-token` with the QA client (secret set by the sample script) → `TokenPair` saved as
  `channelToken`; wrong secret → 403; `/auth/refresh` with its refresh token → new pair;
- identify each case → its `result`; identify by ID and by `C-…`;
- context: asserts the sample group name, topic and statuses are present, and no sample note, outcome or
  respondent name;
- reference-data, then with `If-None-Match` → 304;
- submit a session rating with a context ref → 200; replay → `replay: true`; a ref from another token → 422;
- an anonymous problem report → 200;
- a staff bearer token on context → 403; no token → 401; `PATCH /channel/feedback` → 403;
  `channelToken` on `GET /feedback` → 403.

### Real-Database Checks

- Script runs twice cleanly (the `api_client` table and FK created once); the app starts (Hibernate
  validates `ApiClient`); `channels-service` can't sign in through `/auth/login`; the seeded `!unset` secret
  matches nothing until the `UPDATE` is run.
- Redis after a client sign-in: the `auth:access:*` value has `clientId`; staff sessions written before the
  deploy still work.
- Phone and normalised-ID queries on MySQL (`REPLACE(UPPER(id_number), ' ', '')`), timed against the 300 ms
  budget on a dev-sized table.
- Ward → county, attendance via `group_member_id`, VAWG joins through mediation and legal cases.
- `audit_logs` for a channel submit: `performed_by` = service user id, `endpoint` = `ussd/session-rating`,
  `source` = `HTTP`; a `LIKE` search for the sample ID number returns nothing.
- Redis: the `channel:caller:*` value has no ID number; TTL ≈ 24 h.

## Verification Signature

| # | Signal | Where (Postman folder / request, SQL query, log line) | Expected |
|---|---|---|---|
| V1 | Identify outcomes | Postman 24 · identify requests | IDENTIFIED / SEVERAL / NOT_FOUND / NOT_CONFIRMED per sample case |
| V2 | Minor never linked | Postman 24 · identify the minor by phone and by ID | NOT_FOUND, NOT_CONFIRMED |
| V3 | Context fields | Postman 24 · context | Sample group name, topic and statuses present; no sample note, outcome or respondent name |
| V4 | Cross-token ref refused | Postman 24 · submit with another token's ref | 422 on subjectRef |
| V5 | Submit audited as the service | `SELECT performed_by, endpoint, source FROM audit_logs ORDER BY id DESC LIMIT 1` | Service user id, `ussd/session-rating`, `HTTP` |
| V6 | No ID number leaks | `audit_logs` LIKE search; `redis-cli GET channel:caller:*`; app log grep for the sample ID | No match |
| V7 | Staff and anonymous refused | Postman 24 · staff token and no token on context | 403, 401 |
| V8 | Schema and seeds | Script twice; app start; `/auth/login` as `channels-service` | Clean; UP; login fails |
| V9 | Client sign-in | Postman 24 · `/auth/client-token`, then `/auth/refresh` | `TokenPair` (same fields as `/auth/otp/verify`); refresh gives a new pair; wrong secret 403 |
| V10 | Client rate limit | 11 calls to `/auth/client-token` within a minute | 11th → 429 |

## Open Questions

- **Decided by the PM (2026-11-08):** the context sends full descriptive fields and statuses; the channels
  service chooses what to show. **Safeguarding lead sign-off on VAWG service types and statuses leaving the
  backend is still needed (D4)**; to be noted in #3.
- **Assumed (my call):** a phone shared by an adult and a minor → `SEVERAL`. All active records are
  counted, not only eligible ones, so the minor isn't routed to the adult's record.
- **Assumed (my call):** an ID match on the participant's own phone is recorded as `PHONE`.
- **Assumed (my call):** a VAWG enrolment is listed in flow 1; a legal case while open or closed within the
  window; WEE trainings while ongoing or completed within the window.
- **Needs sign-off before go-live:** label texts (en proposed, sw to supply) by the safeguarding and SRHR
  leads (D4, D15); facility names and `excluded-institution-types` by safeguarding and M&E (D9).
- D14 (minimum age 18, unknown age refused) and D17 (CREAW number accepted) are built as answered here; the
  DPO and field team still confirm them in #3. Both are a setting or one branch.
- **D19, decided (2026-11-08):** third parties sign in with a client key and secret at
  `/auth/client-token` and use the normal bearer `TokenPair`; no OTP, no lockout, a per-key rate limit.
  mTLS stays a later option if the services ever run on different networks.
- **Separate issue (#10):** admin routes to create, rotate and disable API clients (secret shown once).
  Until then clients and secrets are set by hand-run SQL.

## Links

- Issue: https://github.com/egrouptechlab/creaw-merl-backend-service/issues/5
- Contract sections: `docs/participant-feedback-design.md` §3 (becomes the channel API contract), §4, §6–§7
- Related issues / PRs: #3 (decisions), #4 / PR #9 (feedback module), egrouptechlab/creaw-survivor-self-service#1

# #4: Store participant feedback and give staff a feedback queue

**Status:** DRAFT
**Issue:** https://github.com/egrouptechlab/creaw-merl-backend-service/issues/4
**Branch:** `feature/4-feedback-module`
**Type:** feature
**Pillars:** WEE · SRHR · Leadership · VAWG (all, including ratings of counselling, mediation and court sessions and legal cases: R3 reversed 2026-11-07)

<!-- Status moves to "IMPLEMENTED — PR #{number}" when merl-implement opens the PR.
     The headings below are a fixed contract: merl-implement, merl-review-pr, merl-verify and
     merl-sdlc find content by their exact text. Fill them; never rename, reorder or remove one.
     Write "N/A because …" where a section doesn't apply. -->

## Summary

A new `platform.feedback` module stores every piece of participant feedback, from any channel, as a
record staff can read but never change. Problem reports and call-back requests also get a follow-up
record that staff pick up and move to resolved. The portal gets list, detail, follow-up, call-back and
summary routes. Saving feedback is a service here; the channel API that calls it is #5.

## Scope

**In:**
- `feedback` and `feedback_follow_up` tables, entities, repositories.
- `FeedbackService.submit(…)`: every rule that doesn't need the caller's identity resolved (that's #5).
- Portal routes: list, detail, follow-up update, call-back reveal, summary.
- New permission area `FEEDBACK` with `FEEDBACK_READ`, `FEEDBACK_UPDATE`, seeded to the roles below.
- `FeedbackMetricsService` for the summary.
- Contract section, Postman folder and a local sample-data script for verification.

**Out:**
- The channel API, caller tokens, and resolving `subjectRef`s and caller identity: #5.
- The channels service and its menus: egrouptechlab/creaw-survivor-self-service#1.
- Dashboard cards on pillar pages; a portal assignee picker; reassigning to someone else.
- Any portal route that creates, edits or deletes a submission.

**Backward compatibility:** additive only. New routes, tables, area and codes; no existing route,
payload or figure changes.

## Current Behaviour

Nothing exists yet. Relevant current code:

- Permission codes are an area plus action; the catalogue is `shared/security/PermissionCode.java:21-29`
  and the areas `shared/security/PermissionArea.java`. There is no feedback area.
- `RoutePermissionManager.RULES` (`platform/security/config/RoutePermissionManager.java:55-92`) has no
  `/feedback` rule, so any `/feedback` route is refused today.
- `PermissionCode.of(area, action)` returns empty when an area lacks the action
  (`PermissionCode.java:41-44`), which refuses that method: an area with only READ and UPDATE refuses
  POST and DELETE.
- `SENSITIVE_REVEAL` exists but no role holds it (`docs/auth-and-permissions.md:324`), and the portal
  contract says "There is no reveal route" (`docs/portal-api-contract.md:192`).
- `AuditWriter.recordChange(entityType, entityId, action, …)` writes any `AuditAction`, including
  `REVEAL` (`platform/audit/write/AuditWriter.java:58-72`, `AuditAction.java:10`); document downloads
  already write a `DOWNLOAD` row on a GET this way (`platform/documents/service/DocumentQueryService.java:80`).
- The audit log stores payloads and states in full (`platform/audit/write/AuditJson.java`): nothing is redacted
  (decided 2026-11-07), so a feedback row's comment and call-back phone are in its audit row, readable only
  by `AUDIT_READ` holders.
- Pillar narrowing pattern: `ReferralQueryService` uses a `PillarScope` from
  `PermissionEvaluator.findPillarsWith(code)` (`platform/referrals/service/ReferralQueryService.java:84`);
  `PillarScope.includes(pillarId)` (`platform/usermanagement/service/access/PillarScope.java:31`).
- Aggregate counts use `NamedParameterJdbcTemplate` in a module `*MetricsRepository`
  (`pillars/vawg/repository/VawgMetricsRepository.java`).
- Roles holding `PARTICIPANT_READ` today: `MERL_LEAD` (all pillars), `PILLAR_LEAD`,
  `PROGRAM_FIELD_OFFICER` (`docs/auth-and-permissions.md:312-314`). `SYSTEM_SUPER_ADMIN` holds every code.

## Expected Behaviour

- A finished flow saved through `FeedbackService.submit` becomes one immutable `feedback` row; a
  problem report or call-back request also gets a `feedback_follow_up` row at `NEW`.
- A repeated submission (same `sourceRef`) saves nothing and returns the first reference.
- Staff with `FEEDBACK_READ` list and open feedback in their pillars, plus feedback with no pillar.
- Staff with `FEEDBACK_UPDATE` pick up a follow-up, move it forward, add notes, and open the call-back
  number (audited as a reveal).
- Nobody can create, edit or delete a submission through the portal.
- M&E sees summary figures for a date range.

## Design

### Placement

New module `platform.feedback`, **tier 5** (recorded in `docs/architecture.md`): #5 adds checks against
`programmes` and `wee` (tier 4), which tier-4 modules can't do for each other. In #4 it depends on
`platform.pillar` (VAWG id), `platform.usermanagement` (names, permission scope), `platform.audit`,
`platform.enrolment` and `platform.participants` (the participant-name rule), `platform.people` and
`platform.location` (names), and `platform.programmes`, which gains
`ProgrammeMetricsService.findSessionActivityTypes` so the summary groups ratings by activity type
without reading `activity_session` itself.
Packages: `controller`, `service`, `repository`, `model`, `dto`, `mapper`, `config`.

### Routes and Payloads

camelCase. New contract section "Feedback" in `docs/portal-api-contract.md`, and new rows in its
"Route → required code" table.

| Method | Path | Body / query | `data` | Code |
|---|---|---|---|---|
| GET | `/feedback` | `page`, `pageSize`, `type`, `channel`, `pillarId`, `followUpStatus`, `assignedToMe` (bool), `partnerInstitutionId`, `countyId`, `identifiedBy`, `from`, `to` (dates), `search` (reference), `facet=followUpStatus` | Page of `Feedback` (+ `facets`) | `FEEDBACK_READ` (any pillar; rows narrowed) |
| GET | `/feedback/{id}` | — | `Feedback` | `FEEDBACK_READ` |
| PATCH | `/feedback/{id}/follow-up` | `UpdateFollowUp` | `Feedback` | `FEEDBACK_UPDATE` |
| GET | `/feedback/{id}/callback` | — | `{ callbackPhone, callbackTime }` | `FEEDBACK_UPDATE` |
| GET | `/feedback/summary` | `from`, `to` (dates, default the current quarter in Africa/Nairobi), `pillarId?`, `channel?` | `FeedbackSummary` | `FEEDBACK_READ` |

POST and DELETE on `/feedback/**` are refused (`403`): the area has no WRITE or DELETE code.

**`Feedback`**

```json
{
  "id": 91, "createdAt": "…", "updatedAt": "…",
  "reference": "K7Q2MX", "type": "ACCESS_CHALLENGE", "channel": "USSD", "sourceMode": null,
  "identifiedBy": "ID_NUMBER", "participantId": 7, "participantName": "…",
  "pillarId": 2, "pillarName": "Women's Economic Empowerment",
  "enrollmentId": 41, "programmeGroupId": null, "subjectType": null, "subjectId": null,
  "partnerInstitutionId": 12, "partnerInstitutionName": "…", "countyId": 4, "countyName": "…",
  "rating": null, "categoryCode": "WAITED_TOO_LONG", "answers": { "WHERE": "FACILITY" },
  "comment": "…", "language": "sw", "submittedAt": "2026-11-07T08:13:40Z",
  "hasCallback": true, "maskedCallbackPhone": "0712***678", "callbackTime": "MORNING",
  "followUp": {
    "status": "NEW", "assignedTo": null, "notes": null,
    "lastHandledBy": null, "lastHandledAt": null
  }
}
```

- `participantName` only when the caller can read that participant's pillar (`PARTICIPANT_READ`);
  otherwise `null`. A feedback reader without participant access still sees the feedback.
- `followUp` is `null` for types without one. `assignedTo` / `lastHandledBy` are `{ userId, name }`.
- `maskedCallbackPhone` uses `Masking.maskPhone`; `null` when there's no call-back number.

**`UpdateFollowUp`**: `{ "status"?: "IN_PROGRESS", "assignToMe"?: true, "notes"?: "…" }`

| Field | Rule |
|---|---|
| `status` | `FollowUpStatus`. Forward only: `NEW → IN_PROGRESS → RESOLVED → CLOSED`, skipping forward allowed. Backward or from `CLOSED` → `422` "This follow-up can't go back to that status." |
| `assignToMe` | `true` assigns the caller; `false` unassigns (only the current assignee or anyone if unassigned). |
| `notes` | ≤ 2,000 characters. Replaces the notes. Required when moving to `RESOLVED` ("Say what was done.") |

At least one field → else `422` "Send status, assignToMe or notes." Feedback with no follow-up → `422`
"This feedback has no follow-up."

**`GET /feedback/{id}/callback`**: `404` "This feedback has no call-back number." when none. Each call
writes one `REVEAL` audit row (`entity_type = feedback`, `endpoint = /feedback/:id/callback`).

**`FeedbackSummary`**

```json
{
  "from": "2026-10-01", "to": "2026-12-31",
  "sessionRatings": [{ "pillarId": 3, "subjectType": "ACTIVITY_SESSION", "activityTypeId": 8, "activityTypeName": "…", "average": 4.2, "count": 37 }],
  "programmeSatisfaction": [{ "pillarId": 2, "satisfiedShare": 0.81, "count": 52 }],
  "problems": [{ "categoryCode": "WAITED_TOO_LONG", "partnerInstitutionId": 12, "count": 9 }],
  "followUps": { "open": 14, "oldestOpenDays": 6, "averageDaysToResolve": 2.4 },
  "byChannel": [{ "channel": "USSD", "count": 210 }]
}
```

Every figure counts only rows the caller can read (same narrowing as the list). `satisfiedShare` =
programme-feedback rows rated 1–2 ("Very" / "Satisfied") ÷ all programme-feedback rows.

### Data and Schema

Script: `docs/sql/2026-11-07-feedback.sql` (re-runnable: `CREATE TABLE IF NOT EXISTS`, `INSERT … ON
DUPLICATE KEY` for seeds), plus the same in `docs/creaw.sql`.

`feedback` as in `docs/participant-feedback-design.md` §6, **minus the handling columns**
(`handling_status`, `assigned_to`, `handled_at`, `handling_notes` move to `feedback_follow_up`). The
app inserts `feedback` rows and never updates or soft-deletes them; `status` stays `ACTIVE`.

```sql
CREATE TABLE IF NOT EXISTS `feedback_follow_up` (
  `id` INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  -- FollowUpStatus: NEW, IN_PROGRESS, RESOLVED, CLOSED (the table's own workflow, like referral).
  `status` VARCHAR(30) NOT NULL DEFAULT 'NEW',
  `status_description` VARCHAR(255) NULL,
  `is_deleted` BOOLEAN NOT NULL DEFAULT FALSE,
  `feedback_id` INT UNSIGNED NOT NULL,
  `assigned_to` INT UNSIGNED NULL,
  `notes` TEXT NULL,
  `last_handled_by` INT UNSIGNED NULL,
  `last_handled_at` DATETIME NULL,
  -- When it first reached RESOLVED or CLOSED (added during build, for the time-to-resolve figure).
  `resolved_at` DATETIME NULL,
  UNIQUE KEY `ux_feedback_follow_up_feedback_id` (`feedback_id`),
  KEY `ix_feedback_follow_up_status_assigned` (`status`, `assigned_to`)
);
-- FKs: feedback_id → feedback ON DELETE CASCADE; assigned_to, last_handled_by → user ON DELETE SET NULL.
```

Feedback FKs as the design says (participant cascade; lookups `SET NULL`). Seeds: `permission` rows
`FEEDBACK_READ`, `FEEDBACK_UPDATE` (module `FEEDBACK`), and `role_permission` for `MERL_LEAD`,
`PILLAR_LEAD`, `PROGRAM_FIELD_OFFICER`. Enums in code: `FeedbackType`, `FeedbackChannel`
(`USSD`, `WHATSAPP`), `SourceMode`, `IdentifiedBy` (`PHONE`, `ID_NUMBER`, `NONE`), `FollowUpStatus`.
Category, answer and callback-time codes: `merl.feedback.*` config lists. No existing rows are touched.

### Business Rules

| # | Rule (one testable sentence) | Service and method |
|---|---|---|
| R1 | A submission saves exactly one `feedback` row with its type, channel, identification and links. | `FeedbackService.submit` |
| R2 | A submission whose `sourceRef` is already saved returns the saved reference and writes nothing. | `FeedbackService.submit` |
| R3 | Every pillar is accepted, VAWG included. A programme, group or rated subject needs its pillar (422 on `pillarId`), and a subject that belongs to one pillar (VAWG sessions and cases, WEE trainings) must be in it (422 on `subjectType`). Each row is narrowed to its pillar's readers (R10). Changed 2026-11-07: VAWG services can be rated. | `FeedbackService.submit` |
| R4 | `ACCESS_CHALLENGE` and `FOLLOW_UP_REQUEST` get a `feedback_follow_up` at `NEW` in the same transaction; other types get none. | `FeedbackService.submit` |
| R5 | A call-back phone is stored only when the submission says it's safe to call. | `FeedbackService.submit` |
| R6 | `rating` is 1–5 where the type takes one and absent otherwise; codes must be in the configured lists; `comment` ≤ the channel's cap (USSD 120, WhatsApp 500). | `FeedbackService.submit` |
| R7 | `PROGRAMME_FEEDBACK` and `SESSION_RATING` need an identified participant; anonymous callers may submit the other three types. | `FeedbackService.submit` |
| R8 | A new `SESSION_RATING` for the same participant and session replaces the earlier one (the earlier row is kept, set `INACTIVE` with "Replaced by a newer rating." in `status_description`, and left out of lists and figures). | `FeedbackService.submit` |
| R9 | A clashing `reference` → 422 `DUPLICATE` on `reference` (the codebase has no 409; `DUPLICATE` is the contract's duplicate convention); the caller makes a new one. | `FeedbackService.submit` |
| R10 | Lists, details and summaries show rows whose pillar the caller holds `FEEDBACK_READ` for, plus rows with no pillar; another pillar's row → 404. | `FeedbackQueryService`, `FeedbackMetricsService` |
| R11 | A follow-up moves only forward; `CLOSED` is final; `RESOLVED` needs notes. | `FeedbackFollowUpService.update` |
| R12 | `assignToMe` sets the caller as assignee; unassigning is allowed for the assignee or when unassigned. | `FeedbackFollowUpService.update` |
| R13 | Every follow-up change records `last_handled_by` and `last_handled_at`. | `FeedbackFollowUpService.update` |
| R14 | Opening a call-back number writes one `REVEAL` audit row and needs `FEEDBACK_UPDATE` for the row's pillar (any pillar when none). | `FeedbackCallbackService.reveal` |
| R15 | `participantName` is filled only when the caller holds `PARTICIPANT_READ` for one of that participant's pillars. | `FeedbackQueryService` |

R8 note: superseding writes `status` and `status_description` on the earlier row. That's the only
update a submission row ever gets (every other column is `updatable = false`), it's done by the
service, never through a route, and it's audited.

### Permissions

- New `PermissionArea.FEEDBACK(perPillar = true)`; `PermissionCode.FEEDBACK_READ`, `FEEDBACK_UPDATE`.
- `RoutePermissionManager`: `anyPillar(FEEDBACK, "/feedback/**")`, placed before the `anyPillar(AUDIT, …)`
  line; no existing rule matches `/feedback`.
- Narrowing in the service (R10). Pillar-less rows: any `FEEDBACK_READ` holder.
- Who holds them now (D5, "anyone for now"): `MERL_LEAD`, `PILLAR_LEAD`, `PROGRAM_FIELD_OFFICER` get
  both; `SYSTEM_SUPER_ADMIN` has every code. `docs/auth-and-permissions.md` role table updated.
- 401 no token · 403 no `FEEDBACK_*` code, or POST/DELETE · 404 row outside the caller's pillars.

### Audit and Logging

- `Feedback` and `FeedbackFollowUp` register `AuditEntityListener` (`TABLE = "feedback"`,
  `"feedback_follow_up"`). Submit and follow-up updates are `@Auditable`.
- Audit rows keep everything, comment and call-back phone included (no redaction, decided 2026-11-07).
  `AuditWriterTest` checks payloads are stored in full.
- Call-back reveal: `auditWriter.recordChange(Feedback.TABLE, id, AuditAction.REVEAL, null, null)`.
- Logs: `[FEEDBACK][Submit] feedback saved: feedbackId=…, type=…, channel=…, identifiedBy=…`;
  `[FEEDBACK][Replay] …` at DEBUG; `[FEEDBACK][FollowUp] follow-up updated: feedbackId=…, status=…`;
  `[FEEDBACK][Callback] call-back number opened: feedbackId=…` at INFO. Never the
  phone, comment, answers or participant name.

### Classes to Add or Change

| Class | Change |
|---|---|
| `shared.security.PermissionArea`, `PermissionCode` | Add `FEEDBACK`, `FEEDBACK_READ`, `FEEDBACK_UPDATE` |
| `platform.security.config.RoutePermissionManager` | Add the `/feedback/**` rule |
| `platform.programmes.service.ProgrammeMetricsService`, `repository.ProgrammeMetricsRepository`, `dto.SessionActivityTypeDto` | New `findSessionActivityTypes`: each session's activity type, for the summary |
| `platform.feedback.model.Feedback`, `FeedbackFollowUp`, enums | New |
| `platform.feedback.repository.FeedbackRepository`, `FeedbackFollowUpRepository`, `FeedbackMetricsRepository` | New (`findWithFilters`, aggregate SQL) |
| `platform.feedback.service.FeedbackService` | New: `submit(FeedbackSubmissionDto)` |
| `platform.feedback.service.FeedbackQueryService`, `FeedbackFollowUpService`, `FeedbackCallbackService`, `FeedbackMetricsService` | New |
| `platform.feedback.config.FeedbackProperties` | New: `merl.feedback.*` (caps, code lists) |
| `platform.feedback.controller.FeedbackController` | New: the five portal routes |
| `platform.feedback.dto.*`, `mapper.FeedbackMapper` | New |

## Safety and Privacy

- **VAWG:** VAWG feedback, including ratings of counselling and other VAWG sessions, is stored with the VAWG
  pillar, so only `FEEDBACK_READ` holders for VAWG see it (R10). Pillar-less rows (facility ratings, anonymous
  problems, general call-backs) carry no programme, so they can't show VAWG involvement. What the channel shows on a shared phone (neutral labels) is #5's and the channels service's concern.
- **Names:** R15 hides the participant's name from readers who can't read that participant.
- **Contacts:** the call-back phone is masked everywhere except the audited reveal route (R14), and is
  stored only when the caller said it's safe (R5).
- **Free text:** comments may hold names or details; they're shown to feedback readers, never logged,
  and kept in full in audit rows (readable only by `AUDIT_READ` holders).
- **Identification:** `identifiedBy = ID_NUMBER` rows are shown as such, so staff know the number may
  not be the participant's own (D2 accepted risk).

## Ripple

| Item | Affected? | What changes / why not |
|---|---|---|
| Portal | Yes | New feedback screens (list, detail, follow-up, call-back, summary) in `creaw-admin-dashboard` |
| Field app | No | No `/field` route or form changes |
| Channels service | Not yet | It calls `FeedbackService.submit` through #5's channel API, not through these routes |
| Reports and dashboards | No existing figure changes | New figures only in `/feedback/summary`; pillar-summary cards are out of scope |
| Portal contract | Yes | New "Feedback" section, route-code rows, enum catalogue entries |
| Mobile contract | No | No field changes |
| Postman collection | Yes | New folder "23. Feedback" (clean-up becomes "24. Clean-up and sign-out"); merl-platform testing reference and merl-verify updated for the renumbering |
| `creaw.sql` + `docs/sql/` | Yes | Two tables, two permissions, role grants; `docs/sql/2026-11-07-feedback.sql` |
| Permissions and role matrix | Yes | `FEEDBACK` area, two codes, granted to three roles; `docs/auth-and-permissions.md` |
| `RoutePermissionManager` | Yes | `/feedback/**` rule |
| `RedisKeys` | No | No Redis use in this issue (caller tokens are #5) |
| `merl.*` settings / env vars | Yes, settings only | `merl.feedback.comment-max.ussd/whatsapp`, category / answer / callback-time lists; no new env var |
| Plan / architecture docs | Yes | Mark `platform.feedback` built (plan module 24, architecture tier 5) |

**Deploy order:** run `docs/sql/2026-11-07-feedback.sql` on the target database, deploy the backend,
then the portal screens.

## Test Plan

### Service Tests

| Test (behaviour) | Covers |
|---|---|
| saving a session rating writes one row with its links and returns the reference | R1 |
| a replayed `sourceRef` returns the first reference and saves nothing | R2 |
| a VAWG counselling session can be rated in the VAWG pillar; a VAWG subject outside VAWG, or a training outside WEE → 422 on subjectType; a programme link with no pillar → 422 | R3 |
| a problem report and a call-back request get a `NEW` follow-up; a rating gets none | R4 |
| a call-back phone without "safe to call" isn't stored | R5 |
| rating out of range, rating on a type without one, unknown code, comment over the cap → 422 naming the field | R6 |
| an anonymous programme feedback or session rating → 422; anonymous problem, call-back and facility rating save | R7 |
| a second rating of the same session supersedes the first and figures count only the latest | R8 |
| a reference clash → 422 DUPLICATE on reference | R9 |
| a WEE-only reader lists WEE and pillar-less rows only, and gets 404 for an SRHR row by id | R10 |
| follow-up forward moves, skips, backward → 422, from `CLOSED` → 422, resolve without notes → 422 | R11 |
| assign to me, unassign by the assignee, unassign by someone else → 422 | R12 |
| each follow-up change sets last handled by and at | R13 |
| opening a call-back writes one `REVEAL` row; no number → 404 | R14 |
| a feedback reader without participant access sees no participant name | R15 |

### Authorization Tests

`RoutePermissionManagerTest` cases for each route and method: `GET` routes need `FEEDBACK_READ`,
`PATCH …/follow-up` needs `FEEDBACK_UPDATE`, and `POST /feedback`, `DELETE /feedback/{id}` and
`POST …/restore` are refused. No controller binding tests (decided 2026-11-07).

### Postman

Folder "23. Feedback", run after folders 0, 1, 11, with `docs/api-testing/postman/feedback-samples.sql`
loaded (invented rows for every type, pillar-less rows, one VAWG counselling rating): list with each
filter, `facet=followUpStatus`, detail, follow-up assign → in progress → resolved with notes, backward
move → 422, call-back reveal, summary for the sample range, `POST /feedback` → 403.

### Real-Database Checks

- Both tables and FKs created by the script; script runs twice cleanly; app starts (Hibernate validate).
- `findWithFilters` and every summary query run on MySQL with the sample data.
- `audit_logs`: one `UPDATE` row per follow-up change, one `REVEAL` row per call-back open, no comment or
  phone text in any payload.
- Seeds: the three roles hold both codes; `/auth/me` for a `PILLAR_LEAD` QA account lists them.

## Verification Signature

| # | Signal | Where (Postman folder / request, SQL query, log line) | Expected |
|---|---|---|---|
| V1 | Feedback list narrowed by pillar | Postman 23 · list as a one-pillar QA account | Only that pillar's rows plus pillar-less rows |
| V2 | Follow-up workflow | Postman 23 · PATCH follow-up sequence | `NEW → IN_PROGRESS → RESOLVED`; backward → 422 |
| V3 | Call-back reveal audited | Postman 23 · GET callback; `SELECT action, endpoint FROM audit_logs ORDER BY id DESC LIMIT 1` | Unmasked number returned; `REVEAL`, `/feedback/:id/callback` |
| V4 | Submissions can't be created or deleted | Postman 23 · `POST /feedback`, `DELETE /feedback/{id}` | 403 both |
| V5 | Summary figures | Postman 23 · GET summary | Counts match the sample script's rows |
| V6 | No sensitive text in audit | `SELECT input_payload, new_state FROM audit_logs WHERE entity_type LIKE 'feedback%'` | No comment or phone text |
| V7 | Schema and seeds | Script run twice; app start; `/auth/me` | Clean; app UP; codes listed |

`FeedbackService.submit` has no HTTP route until #5, so its rules (R1–R9) are proven by service tests
here and end to end in #5's verification.

## Open Questions

- **Assumed (#3 D3, D6, D8 recommendations):** anonymous callers may send problems, call-backs and
  facility ratings; questions fixed per release and the latest rating wins (R8); comment caps 120/500.
  All are settings or one rule, so a different answer is a small change.
- **Assumed (my call):** no daily submission cap per phone, in line with D2's "no limits". The design
  doc §7 still lists one; to be removed there when #5 is specced.
- **Assumed (my call):** "pick up" model: staff assign only themselves (`assignToMe`); assigning
  someone else waits for the dedicated role (D5).
- **Assumed (my call):** `RESOLVED` needs notes; follow-ups only move forward; no reopen.
- **Assumed (my call):** "satisfied" = programme-feedback rating 1–2 on the five-point scale.
- Response-time target for follow-ups: not set (D5); the summary shows waiting days without a target.

## Links

- Issue: https://github.com/egrouptechlab/creaw-merl-backend-service/issues/4
- Design: `docs/participant-feedback-design.md` §2 (placement), §6 (data), §7 (rules), §8 (portal)
- Decisions: #3 and `docs/analysis/issue-3.md`
- Related: #5 (channel API), egrouptechlab/creaw-survivor-self-service#1 (USSD)

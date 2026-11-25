# Module brief 20: programmes, groups, sessions and attendance

Plan module: 19, `platform.programmes`. Brief number 20 avoids the existing `19-wros.md`.

Status: approved for implementation.

## Goal

Complete programme groups, activity sessions and attendance for the portal and field app.
Reuse the existing activity-type and topic lookups, shared participant registration and enrolment,
permission evaluator, audit listener, document services and assignee services. Keep business
rules in focused platform programme services used by both channels.

## Sources and prerequisites

- `docs/backend-modules-plan.md`: module 19, module boundaries and engineering conventions.
- `docs/mobile-api-contract.md`: Groups, Group forms, Documents and offline replay semantics.
- `docs/portal-api-contract.md`: activity sessions, attendance and facilitator rules.
- `docs/auth-and-permissions.md` and `docs/authorization-design.md`: canonical pillar-scoped grants.
- `docs/creaw.sql`: existing `programme_group`, `programme_group_member`, `activity_session`
  and `activity_attendance` tables.
- Existing activity types/topics, pillar, location, participant/enrolment directory, assignees,
  user directory, document capture/query and audit services.

## Proposed contract additions

These replace generic programme table/form dispatch, not the existing lookup routes.
Every body is a named Lombok POJO with builder binding and DTO validation annotations;
there is no raw JSON request, generic payload reader or handwritten answer allowlist.
Unknown fields and invalid types/constraints return 422 `VALIDATION_FAILED`.
IDs are positive integers; offline identifiers are UUIDs.

### Groups

| Route | Request / result | Permission |
| --- | --- | --- |
| GET `/field/pillars/:pillar/groups` | Existing approval-status/search/paging filters; group summaries without members | `PARTICIPANT_READ` on pillar |
| POST `/field/pillars/:pillar/groups` | Existing NewGroup fields as a typed request; 201, or 200 on replay | `PARTICIPANT_WRITE` on pillar |
| GET `/field/groups/:id` | Existing Group response including active members | `PARTICIPANT_READ`, narrowed to group's pillar |
| GET `/pillars/:pillar/groups` | Same filters and group summaries | `PARTICIPANT_READ` on pillar |
| GET `/pillars/:pillar/groups/:id` | Group with active members | `PARTICIPANT_READ` on pillar |
| POST `/pillars/:pillar/groups/:id/approve` | No body; updated Group | `GROUP_APPROVE` on pillar |
| POST `/pillars/:pillar/groups/:id/reject` | `{ reason }`, required nonblank text, max 255; updated Group | `GROUP_APPROVE` on pillar |
| POST `/pillars/:pillar/groups/:id/members` | `{ name, participantId?, joinedOn }`; created member | `PARTICIPANT_UPDATE` on pillar |
| PATCH `/pillars/:pillar/groups/:id/members/:memberId` | `{ name?, leftOn? }`; updated member | `PARTICIPANT_UPDATE` on pillar |

Group submission retains `clientId`, name (2-160 characters), typeCode, optional wardId/venue,
at least one typed member and submittedAt. Member names are nonblank, max 160; venue max 160.
Group types come from the existing SRHR group-type or WEE training-track options.
Only SRHR and WEE groups are supported. A referenced ward and participant must be active.
A registered participant may appear once per group, including historical membership, matching
the database unique key. A member's participant link is immutable.

New groups are PENDING, with server-generated `GRP-<1000 + id>` and null projectId.
Only PENDING groups may be approved or rejected; a second decision returns 422.
The submitter cannot decide their own group (403), following the existing maker-checker pattern.
Approval records approvedBy/approvedAt; rejection also records its reason.
Rejected groups remain readable; resubmission/reopening is out of scope.
Member changes do not reset approval. Leaving is recorded with leftOn, not physical deletion;
leftOn must not precede joinedOn. Rejoining/relinking is out of scope.
Existing attendance retains references to departed members.

Field submission replay checks the original group's pillar before returning it unchanged.
An inaccessible group's identifier returns 404; an unwritable new pillar returns 403.
Group reads expose names and IDs, not raw participant phone or identity numbers.

### Portal activity sessions and attendance

| Route | Request / result | Permission |
| --- | --- | --- |
| GET/POST `/pillars/:pillar/activity-sessions` | Filtered page / typed session create | `RECORD_READ` / `RECORD_WRITE` on pillar |
| GET/PATCH `/pillars/:pillar/activity-sessions/:id` | Session / typed partial update | `RECORD_READ` / `RECORD_UPDATE` on pillar |
| DELETE `/pillars/:pillar/activity-sessions/:id` | Soft-deleted session | `RECORD_DELETE` on pillar |
| POST `/pillars/:pillar/activity-sessions/:id/restore` | Restored session | `RECORD_DELETE` on pillar |
| GET/POST `/pillars/:pillar/activity-sessions/:id/attendees` | Paged attendance / typed attendance create | `RECORD_READ` / `RECORD_WRITE` on pillar |
| DELETE `/pillars/:pillar/activity-sessions/:id/attendees/:attendanceId` | Soft-deleted attendance | `RECORD_DELETE` on pillar |
| POST `/pillars/:pillar/activity-sessions/:id/attendees/:attendanceId/restore` | Restored attendance | `RECORD_DELETE` on pillar |

Portal JSON follows existing snake_case session/attendance DTO conventions.
Session create contains activity_type_id, optional activity_topic_id/topic, session_date,
optional venue/enrollment_id, exactly one facilitator_user_id or facilitator_professional_id,
and optional notes. The route supplies pillar_id. PATCH cannot move a session between pillars,
enrolments or groups. Null means unchanged; blank optional text clears it.
Facilitators use existing owner-service eligibility checks; no cross-module repositories.
Type belongs to the pillar or is shared; topic belongs to the type.
Retired type/topic rows remain readable, but new selections must be active.
Session list filters include dates, activity type, group and enrolment, plus standard paging/deletion filters.

Attendance create accepts exactly one participant_id, group_member_id or attendee_name.
Resolve participant/member eligibility through existing owner services and the session's pillar/group.
Reject duplicates per session, including previously deleted rows; restoration is explicit.
Soft-deleting a session does not physically delete attendance; inactive sessions cannot accept new attendance.
Response counts exclude deleted attendance. Do not silently restore or overwrite historical rows.

### Typed field captures

| Route | Request | Result / permission |
| --- | --- | --- |
| POST `/field/groups/:id/srhr-sessions` | SRHR session capture | 201 Record, 200 replay; `RECORD_WRITE` on group's pillar |
| POST `/field/groups/:id/wee-training-sessions` | WEE training session capture | 201 Record, 200 replay; `RECORD_WRITE` on group's pillar |
| POST `/field/groups/:id/attendance` | Group attendance capture | 201 Record, 200 replay; `RECORD_WRITE` on group's pillar |
| GET `/field/groups/:id/records` | Existing formCode/paging filters | Record page; `RECORD_READ` on group's pillar |

SRHR/WEE requests contain clientId, their concrete annotated answers DTO, optional typed documents
and occurredAt. Answer keys and stored columns remain those in the mobile contract.
SRHR sessionDate defaults to the UTC date of occurredAt; WEE sessionDate remains required.
Session facilitator/trainer uses the existing typed PersonPick semantics. An OTHER name is
stored in notes as specified in the mobile contract; do not introduce a facilitator-name column.
Responses retain Record formCode for identification; create requests do not accept formCode.

Timestamp decision (2026-10-30): the user declined new `occurred_at` columns. Initial and
replay/read group records therefore use stored server `created_at` for response `occurredAt`;
the device timestamp is not recoverable. Input `occurredAt` still drives monotonic group activity.

Attendance contains clientId, required positive sessionId, typed answers.members
(presentMemberIds, addedNames, optional nonnegative totalMembers), documents and occurredAt.
The server ignores totalMembers as an authoritative count and derives it on reads.
Session must belong to this group; group must be APPROVED for new sessions and attendance.
An existing replay is returned without creating rows or documents again; its group/session must match.
Absent sessionId returns 422 `SESSION_REQUIRED`, preserving the existing mobile error contract.
SRHR presentMemberIds identify active participants enrolled in SRHR, not only group members.
WEE presentMemberIds identify current members of that group.
Duplicate IDs within a sheet or attendees already recorded for that session return 422.
Walk-in names are nonblank, at most 160 characters.

Reject an empty sheet (no IDs and no added names) with 422: the current replay key exists only
on attendee rows and cannot persist an empty-sheet receipt. This avoids success without replay safety
and needs no new table. Future support for empty sheets requires a separate approved storage change.
Sheet rows share source_client_id; documents link to the sheet's first attendance row as
specified by the mobile contract. Record id remains the session ID.
Every successful new capture updates group.last_activity_at monotonically.

`/field/sync`, sessionClientId resolution, dashboards, notification delivery and upload-byte storage
are not part of this module. Future sync must delegate typed operations to these same services.

## Implementation design

- Keep all new code under `platform.programmes`, grouped by group, session and attendance responsibilities.
- Domain entities mirror the four existing tables and register the audit listener.
- Named query/intake/update/approval/member/attendance services; no facade or generic repositories.
- Mappers own entity/request/response conversion; reusable DTOs live in individual files.
- Reuse owner services for names, roster/participant/enrolment lookups, location checks, assignees
  and document rules. Add narrow batch service methods only where actually needed.
- Route permission rules precede broad pillar/field rules; row-level checks enforce the stored pillar.
- New writes are transactional and annotated with the actual audit payload index.
- No new Redis keys or tables are planned; no Flyway.
- Existing ORM JSON answer columns elsewhere are unrelated and remain unchanged.

## Done when

- Service tests prove group eligibility, replay ownership, maker-checker and single approval decision,
  historical membership, session ownership and facilitator rules, roster checks, duplicate/replayed sheets,
  document ownership and monotonic activity timestamps.
- Controller tests prove typed binding, annotation validation, exact error fields/status codes,
  new/replayed responses, permission failures and masking/no sensitive contacts in responses.
- Architecture and route-coverage tests pass; existing lookup behavior remains unchanged.
- Update mobile/portal contracts and module plan to reflect approved routes and decisions.
- Full Gradle build passes. Mockito/MVC tests do not verify live JPQL, MySQL uniqueness/collation,
  Hibernate audit-listener behavior or transaction rollback; report these as unverified.

## Raise before coding

Approve the proposed portal group/member routes, maker-checker/review behavior, typed mobile routes,
empty-sheet rejection and scope above. Any new schema or permission code requires separate approval;
this proposal reuses current schema and canonical permissions.

## Verification coverage

| Acceptance area | Service/controller coverage |
| --- | --- |
| Pending intake, active roster/ward, duplicate membership, generated code, same-pillar replay | `GroupWorkflowTest` |
| Maker-checker, final approval/rejection and membership history | `GroupWorkflowTest` |
| Stored-pillar scoping, forbidden new writes, group-before-session lock ordering | `ProgrammeAccessTest` |
| Typed SRHR/WEE sessions, UTC fallback date, active codes, options parents, documents and monotonic activity | `GroupSessionCaptureServiceTest` |
| Sheet identity mapping, group/session replay ownership, first-row documents and approval gate | `GroupAttendanceCaptureServiceTest` |
| Facilitator/enrolment/type/topic checks, retired selections, roster eligibility, duplicate history and soft deletion/restoration | `SessionAndAttendanceServiceTest` |
| Stored answers, current member counts, removed-attendee filtering and server timestamp reads | `GroupActivityQueryServiceTest` |
| Lombok POJO binding, nested annotations, unknown fields, exact SESSION_REQUIRED/GROUP_NOT_APPROVED codes, 201/200 and permission gates | `ProgrammeControllersTest` |
| Every new route's grant, approval steps, restore semantics and module isolation | `RoutePermissionManagerTest`, `ModuleBoundariesTest` |

Mockito/MVC coverage does not execute JPQL/native SQL or verify MySQL uniqueness/collation,
database lock behavior, Hibernate audit listeners or transaction rollback. Sync, dashboards,
curriculum composition, notifications and file-byte upload remain outside this approved scope.

# Module brief 21: pillar summaries

Plan module: 21, `dashboard`, first slice. `GET /dashboard`, `view=overview` and `form-options`
are out of scope (decided 2026-10-31).

Status: approved and implemented 2026-10-31 (uncommitted on `feature/pillar-summaries`). Both routes returned 200 for
every pillar over HTTP on MySQL 8.0.46, the portal figures matched the independent counts, and `cards.trainees` matched
the placement rows of the adjustments file. `./gradlew build` passes.

## Goal

Return the pillar page header, pipeline and cards for the portal, and the pillar Home metrics for
the field app. Every count is written once, in the module that owns its table, and both routes use
it (plan module 21, *Key rule*).

## Sources and prerequisites

- `docs/portal-api-contract.md`: GET `/pillars/:pillar/summary`.
- `docs/mobile-api-contract.md`: *Pillar home summary*, GET `/field/pillars/:pillar/summary`.
- `docs/backend-modules-plan.md`: module 21; module tiers and boundaries.
- `docs/creaw.sql`: enrollment, participant, organisation, stage_definition, vawg_*, wee_*,
  skilling_training_enrollments, activity_session/attendance/type/topic, programme_group_member,
  project.
- `application.yml`: `WEE_TRAINING_MODULE`, `WEE_TRAINING_TOPIC`, `DASHBOARD_METRIC`.
- Existing services: `PillarService`, `PipelineService`, `LocationService`, `UserDirectoryService`,
  `LiveEnrollmentService`, `ProjectReadService`/`ProjectGrantMetricsService`.

## Routes

| Route | Permission (decided 2026-10-31) | Result |
| --- | --- | --- |
| GET `/pillars/:pillar/summary?period=` | `REPORT_READ` on that pillar; every block is returned in full | the contract's portal blocks, camelCase throughout |
| GET `/field/pillars/:pillar/summary` | `PARTICIPANT_READ` on that pillar (already routed) | `{ pillarId, metrics: [{ code, value }] }` |

The contract's retired codes map as follows: `DASHBOARD_VIEW` → `REPORT_READ` (portal),
`PARTICIPANT_READ` (field); the per-block `FIELD_SUBMISSION_VIEW`, `COUNSELLING_VIEW`,
`MEDIATION_VIEW` and `RECORD_READ` nulls are dropped, because the cards are aggregate counts.

The portal section still shows `snake_case`. It moves to camelCase with this module, as
`portal-api-contract.md` (*JSON is camelCase everywhere*, decided 2026-10-28) requires of a section
when it is built. Confirm this with the portal client's owner before building.

`:pillar` is a code (case-insensitive) or an id of an active pillar. `RoutePermissionManager` refuses
any other value with a 403 before the controller runs, as it does for every pillar route. `period`
is `quarter` (default), `year` or `all`; any other value means `quarter`, so it binds as a string,
not an enum. Quarter and year are the current calendar quarter/year in Africa/Nairobi; "today" and
"this quarter" use the same zone.

## Counting rules

"Live enrolment" means what `LiveEnrollmentService` means: not deleted, and record status `ACTIVE`.
Every count ignores soft-deleted rows (`is_deleted`), and a row that belongs to an enrolment counts
only when that enrolment is live and in the pillar. Sessions and grant applications can have no
enrolment (`enrollment_id` is null); those still count.

A **person** on attendance is the row's `participant_id`, else its group member's `participant_id`,
else its `group_member_id`, else its walk-in `attendee_name` (ignoring case and surrounding spaces),
so someone recorded both ways counts once. WEE attendance is recorded by member, a member need not
have a participant, and a sheet can add walk-ins by name alone.

**Portal header and pipeline (all pillars)**
- `pillar`: id, code, name, leadUserId, leadName, status.
- `pipeline`: id, name, stages[{ id, stepNo, name, count }], or `null` when the pillar has no active
  pipeline. `PipelineStagesResponseDto` has no name today, so add it.
- `stages[].count` = live enrolments whose `current_stage_id` is that stage: enrolments at that exact
  stage, unlike `reached` (contract, stage funnel). Stage events can't give this figure, because
  `SKIP`, `UNDO_SKIP` and `CLOSE_STAGE` move an enrolment without an `ADVANCE`. Enrolments past the
  last stage have no current stage and count at none.
- `enrollments.total` = live enrolments; `active` = those whose `enrollment_status` is null or not
  `CLOSED`. The null must be handled explicitly: WROs and Leadership have no status, and a plain
  `<> 'CLOSED'` drops them. Only VAWG ever closes an enrolment, so `active` equals `total` elsewhere.
- `enrollments.counties` = distinct county names, alphabetical, of the wards of the enrolments'
  participants and, for organisation enrolments, of their organisations.
- `projects`: active projects of the pillar, soonest `end_date` first (no date last), at most 8, as
  `ProjectCard { id, name, pillarId, donorName, endDate, applicationsCount, awardedTotal,
  reportsOverdue }`. `ProjectReadService` lists in id order, so this needs a new query and a mapping
  from the project read model.

**`cards.vawg` (VAWG)**
- `survivors` live enrolments; `openCases` legal cases with no `closed_date`; `concluded` legal
  cases with a `closed_date`;
- `counsellingSessions` all sessions; `counsellingThisQuarter` sessions dated this quarter;
- `openMediations` mediation cases with no `outcome` (there is no status column; `MediationStatus`
  is derived); `mediationsResolvedThisQuarter` cases with outcome `RESOLVED` and `closed_date` this
  quarter.

**`cards.sessions` (SRHR, WEE)**: `{ period, summary, coverage }`, for the requested period.

`summary`:
- `sessionsHeld` sessions of the pillar, group training sessions included; `peopleReached` distinct
  people on their attendance;
- `topicsCovered` distinct planned topics delivered; `topicsPlanned` active topics of the pillar's
  active activity types, plus, for WEE, the active `WEE_TRAINING_TOPIC` items;
- `activeTypes` active activity types, plus, for WEE, the active `WEE_TRAINING_MODULE` items.

`coverage[]`:
- Per active activity type: its active topics in `sequence_no` order with `sessions` and
  `lastDelivered` (null when none). `otherTopics[]`: sessions of that type with no curriculum topic,
  grouped by their `content_summary`.
- WEE training sessions have no activity type (`activity_type_id` is null); they carry
  `training_module_code` and `training_topic_code`. Each active `WEE_TRAINING_MODULE` is an entry with
  `activityTypeId: null` and the module's label as `name`. Its topics are the `WEE_TRAINING_TOPIC`
  items under it in list order, with `topicId: null`, the item's label and `sequenceNo` = its order.
  `otherTopics` is empty.

**`cards.curriculum` (SRHR)** (rule decided 2026-10-31; the contract leaves it open)
- `participants` = live SRHR enrolments. Each is placed in one bucket by the distinct planned SRHR
  topics it has attended: `Not started` (none), `In progress` (some), `Completed` (all planned).
  Buckets are always listed in that order, zero counts included.
- `behind` = `In progress` participants with no SRHR attendance in the last 30 days.

**`cards.trainees` (WEE)**
- `enrolled` live placements; `completed` and `droppedOut` by `training_status`;
- `completionRate` = completed ÷ (completed + dropped out), rounded %, `null` when both are 0;
- `inWork` = completed placements whose `current_work_status` is `employed` or `self_employed`;
  `inWorkRate` = inWork ÷ completed, rounded %, `null` when none completed.

Cards absent for a pillar are omitted (Leadership and WROs get no cards). `pipeline`, `completionRate`
and `inWorkRate` are written as `null`, so leave-out-nulls goes on the cards object only.

**Field metrics** (the mobile contract's table; order follows `DASHBOARD_METRIC`)

| Pillar | Codes |
| --- | --- |
| VAWG | `OPEN_CASES` (live enrolments with status `OPEN`), `HIGH_RISK_CASES` (of those, latest risk assessment `HIGH` or `SEVERE`; latest = highest `assessment_date`, then highest id) |
| WEE | `IN_PIPELINE` (live enrolments with no `GRADUATED` graduation), `GRANTS_PENDING` (applications `ACTIVE`, `PREPARED`, `REVIEWED`), `IN_TRAINING` (enrolments with a live `ongoing` placement) |
| SRHR | `REACHED_THIS_QUARTER` (distinct people attending SRHR sessions dated this quarter), `SESSIONS_TODAY` |
| Leadership, WROs | `[]` |

## Decided design

- Package: `reporting` (tier 5, the cross-pillar aggregation module, which already owns the
  project read model). `PillarSummaryController` (portal), `FieldPillarSummaryController`,
  `PillarSummaryQueryService`, `FieldPillarMetricsService`, one DTO per file, a mapper.
- Counts live in their owners as read-only methods: `pillars.vawg` (`VawgMetricsService`),
  `pillars.wee` (`WeeMetricsService`), `platform.programmes` (`ProgrammeMetricsService`) and
  `platform.enrolment` (`EnrollmentMetricsService`), returning small count DTOs. Aggregate SQL through
  `NamedParameterJdbcTemplate` in each owner's `*MetricsRepository`; no record rows are loaded to
  count them. Live enrolments are the exception: `EnrollmentMetricsService` loads a small projection
  of each, as their ids have to cross modules anyway.
- Live enrolments cross modules as ids. `EnrollmentMetricsService` returns the pillar's live
  enrolment ids and the owners filter on them (`enrollment_id in (:ids)`), returning zeros for an
  empty list. No metrics query reads the `enrollment` table outside `platform.enrolment`: that would
  break the module rule without failing `ModuleBoundariesTest`, which only sees class dependencies.
- One read-only transaction per request; no audit row (reads); no caching.
- `RoutePermissionManager`: `pillarFromPath(REPORT, "/pillars/{pillar}/summary")` ahead of the
  `/pillars/vawg/**`, `/pillars/wee/**` and `/pillars/**` rules.
- No schema change.

## Done when

- Both routes return the contract shapes for each pillar, with the rules above, in camelCase.
- Each card and each field metric has a named service test; controller slices cover 200, 401,
  403 (no `REPORT_READ` / `PARTICIPANT_READ` on that pillar, or an unknown or inactive pillar) and
  `period` fallback; the route-permission coverage test includes the new route.
- The figures match hand-counted results on the `creaw.sql` seed (plan module 21). The seed has no
  `skilling_training_enrollments` rows, so add some first (data only). The hand-count covers
  at least: a skipped stage, a WRO `active` count, a WEE training session in `coverage`, a person
  recorded by member and by participant, and an open mediation.
- `./gradlew build` passes.

Mockito tests can't check the aggregate JPQL, because they stub its results; the hand-count is what
verifies those queries. Record its figures in the module report.

## Raise these

- Portal contract: the retired permission codes and the dropped per-block `null`s; the summary
  section's camelCase names, including `ProjectCard`; `pipeline.stages[].count`, which should read
  "enrolments at that exact stage" instead of "with an event at that stage"; an unknown pillar is a
  403; the WEE module entries in `coverage[]`.
- Mobile contract: the retired permission codes; "counts only rows the caller may see" no longer
  applies, as the route's pillar permission covers the whole pillar.
- `docs/backend-modules-plan.md`: modules table and module 21 still name a `dashboard` package; this
  slice lives in `reporting`.

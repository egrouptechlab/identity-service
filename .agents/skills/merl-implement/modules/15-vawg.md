# Module brief 15: `vawg` (survivor services: paths, counselling, risk, mediation and legal cases)

**Package ownership.** `pillars.vawg`; domain workflows and portal/field services remain in this module.

Plan: *Modules → 15. `vawg`* (tier 4, pillars). Contracts: portal *Pillar programme records* (tables
`counselling_session`, `mediation_case`, `mediation_session`, `legal_case`, `court_session`; *Business rules*;
*Derived fields on read*; *Redaction*), *Data models*; mobile *Records* (`VAWG_*` forms), *Enrolments and stage
events* (service paths, progress), *Sensitive values*, *Open questions*. Schema: `vawg_enrollment_service_paths`,
`vawg_counselling_sessions`, `vawg_risk_assessments`, `vawg_mediation_cases`, `vawg_mediation_sessions`,
`vawg_legal_cases`, `vawg_court_sessions`.

## Goal

A survivor enrolled in VAWG receives services along open service paths: counselling, mediation and legal
action, with risk assessed along the way. Field staff record sessions and open cases from the app, and the
portal tracks mediation and court progress through to closure. Each rule is written once, in a service both
channels call. Global `READ` intentionally exposes VAWG/survivor records across all pillars; there is
no pillar-level authorization boundary. Notes remain subject to response and audit redaction rules.

## Prerequisites

- Built: `enrolment` (`PillarEnrollmentExtension` to implement; `StageEngine.advanceTo`; live enrolments;
  `recordActivity`), `people` (`AssigneeService` for counsellors, advocates and mediators; names), `documents`
  (`DocumentCaptureService` for `LEGAL_CASE` / `MEDIATION_CASE` documents), `participants` (names), `pillar`,
  `usermanagement` (`PermissionEvaluator`, `UserDirectoryService`), the audit write path. `CaseType` and
  `DefaultRoute` are already in `pillars.vawg.model`.
- Seeded: 12 service paths, VAWG enrolments, 4 legal cases, mediation cases and sessions, court and
  counselling sessions; only global `READ`, `WRITE`, `UPDATE` and `DELETE` are effective grants.
- VAWG ownership and enrolment relationships remain domain validations; they do not restrict access
  based on the caller's role-assignment pillar.

## Routes

Portal (camelCase JSON; under `/pillars/vawg/…` beside `enrolments` and `assignees`, replacing `?table=`):

| Route | Permission | Notes |
| --- | --- | --- |
| `GET /pillars/vawg/counselling-sessions`, `GET /…/:id` | `READ` | `enrollmentId` filter; server numbers sessions |
| `POST /pillars/vawg/counselling-sessions` | `WRITE` | Creates a session |
| `PATCH /pillars/vawg/counselling-sessions/:id` | `UPDATE` | Corrects a session |
| `GET/POST/PATCH /pillars/vawg/mediation-cases`, `POST …/:id/close` | Method-based global CRUD | `include=sessions,documents`; `mediationStatus` filter; close uses workflow validation |
| `GET/POST/PATCH/DELETE /pillars/vawg/mediation-sessions` | Method-based global CRUD | `mediationCaseId` filter |
| `GET/POST/PATCH /pillars/vawg/legal-cases`, `POST …/:id/close` | Method-based global CRUD | Escalation and close are workflow/body-dependent rules, not extra grants |
| `GET/POST/PATCH/DELETE /pillars/vawg/court-sessions` | Method-based global CRUD | `legalCaseId` filter |

Field: the services behind `VAWG_RISK_ASSESSMENT`, `VAWG_COUNSELLING_SESSION`, `VAWG_LEGAL` and
`VAWG_MEDIATION_SESSION` (the contract's permissions, `clientId` replay, 422 `PATH_NOT_ACTIVE`) are built and
tested now. The records route (`/field/participants/:id/enrolments/:pillar/records`) and its `formCode`
dispatch come with `field`.

## Decided design

- **Stored codes go upper-case** (standing rule): `session_type`, `outcome`, `court_status`,
  `mediation_outcome` as enums (`CounsellingSessionType`, `CourtSessionType`, `CourtSessionOutcome`,
  `CourtStatus`, `MediationCaseOutcome`, `MediationSessionOutcome`, `RiskLevel`). A hand-run
  `docs/sql/2026-10-28-vawg-codes-upper-case.sql` upper-cases the rows and rewrites `ck_court_session_outcome`
  to `'JUDGMENT_DELIVERED'` / `'JUDGMENT'`; `docs/creaw.sql` changes to match.
- **Service paths** (`ServicePathService`, implementing `PillarEnrollmentExtension` for `VAWG`): opened from
  `answers.servicePaths` on enrolment and by `ADD_PATH` (re-opening clears `closed_at`), all closed on
  `SUPPORT_PLAN`, read as `servicePaths`; progress `COUNSELLING_SESSIONS`. `requireOpenPath(enrollmentId, code)`
  gives the field forms their 422 `PATH_NOT_ACTIVE`.
- **Lifecycle split by step**, one package per feature:
  - `counselling/`: `CounsellingSessionService` (log, correct; server `session_no` counting removed ones;
    first session `PSYCHOLOGICAL_FIRST_AID`, later `FOLLOW_UP` from the app), `CounsellingSessionQueryService`;
  - `risk/`: `RiskAssessmentService` (app only; advances the enrolment to `RISK_ASSESSMENT` through
    `StageEngine.advanceTo`);
  - `mediation/`: `MediationCaseService` (open, edit, close), `MediationSessionService` (log, correct,
    remove; the app's first session opens a case), `MediationQueryService`;
  - `legal/`: `LegalCaseIntakeService` (open, escalate from mediation), `LegalCaseClosureService`,
    `CourtSessionService` (log, correct, remove), `CaseSummary` (recomputes `court_status`, `next_court_date`,
    `ruling_date` after every court session write, in one place), `LegalCaseQueryService`.
- **One entry per case and session.** Each case and session table has one write path (create, correct,
  remove, close) and one detail DTO built from its columns plus the derived fields. The portal and the app
  call the same methods: the app's form answers are translated onto that DTO, never a second path or
  shape. A form answer with no column is mapped onto the column the table has or refused. No new columns:
  an `OTHER` advocate → 422, and `VAWG_LEGAL`'s `notes` → `outcome_notes`.
- **The portal's rules as written**: adjournment reason only on `ADJOURNED`; `nextSessionDate ≥ sessionDate`;
  `JUDGMENT_DELIVERED` only on a `JUDGMENT` session and nothing new after it; closed cases locked;
  closing a mediation sets `outcome` + `closedDate` (`RESOLVED` needs `agreementTerms`, `ESCALATED` → 422);
  server-maintained summary fields → 422 when written. Escalation is one transaction: new case, mediation
  closed as `ESCALATED` with `escalated_to_legal_case_id`, case gets `mediationAttempted: true` and
  `mediationOutcome: UNRESOLVED`. Each write is audited by the entity listener (so the recomputed case and
  the closed mediation get their own rows).
- **People**: a named counsellor, advocate or mediator must be in that role's assignee list (422 otherwise).
- **Derived fields** as the contract lists, built in mappers: `caseNumber` (`CRW-VAWG-0001`, `CRW-MED-0003`
  from the id), `caseTypeRoute`, `caseTypeRequiresForms`, counts and last dates, `mediationStatus`,
  participant names. The enrolment register's VAWG fields (`counsellingCount`, `hasLegalCase`,
  `hasOpenMediation`, …) come through a new extension method on `PillarEnrollmentExtension`.
- **Notes are not masked** (decided 2026-10-28): `notes`, `safetyPlan`, `agreementTerms`, `outcomeNotes` and
  `respondentName` are returned as stored to any caller with global `READ`. They are never logged, and the
  audit redactor already hides them in audit rows.
- **Lombok DTOs, camelCase, mappers build every DTO, small methods**, as `enrolment` and `referrals`.

## Build order (each step compiles, is tested and is a commit)

1. Codes script, enums and entities for all seven tables.
2. Service paths through the extension (enrolment's `servicePaths`, `ADD_PATH`, `SUPPORT_PLAN` start working).
3. Counselling (portal routes + the field form service).
4. Risk assessments (field form service, stage advance).
5. Mediation cases and sessions.
6. Legal cases, court sessions, case summary, closure and escalation.
7. The enrolment register's VAWG fields and progress.

## Done when

- Every rule in the portal's *Business rules* for counselling, mediation and legal cases has a named test,
  each refusal included, and both channels reach it through the same service.
- Session numbering, the case summary and escalation behave as the contract says; closed cases are locked.
- Path-bound forms are refused with `PATH_NOT_ACTIVE`; a risk assessment advances the enrolment; replays
  return the same record.
- Audit rows redact notes, safety plans, agreements and respondent names.
- Enrolment's `servicePaths`, `ADD_PATH`, path closing and VAWG progress work.
- `ModuleBoundariesTest` stays green.

## Decisions (2026-10-28)

1. **Routes** under `/pillars/vawg/…`; removals are `DELETE`, closing is a `/close` action.
2. **Form services now, the records route with `field`.**
3. **One entry per case and session, consistent with the table** (above); so no `advocate_name` or
   `filing_notes` columns.
4. **Mediation case type:** an app first session without `caseType` → 422 (the contract's interim rule).
5. **No masked notes:** note fields are returned as stored; only phone and ID numbers are masked.

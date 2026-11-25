# Module brief 17: WEE skills training

**Ownership.** Training and skills development are part of WEE, not a separate pillar or module.
Training records must belong to WEE enrolments. Keep the existing `skilling_training_enrollments`
and `skilling_training_attendance` table names for compatibility; their names do not establish a
separate pillar boundary.

Sources: `docs/backend-modules-plan.md` (WEE and former skilling scope), `docs/portal-api-contract.md`
(training enrollment rules and derived handoff fields), `docs/mobile-api-contract.md`
(`SKILLING_TRAINING_PLACEMENT` and `SKILLING_ATTENDANCE`), and `docs/creaw.sql`.

## Goal

Implement WEE skills training records for the portal and field app, including placements and
attendance. The training subject may be a practical or business skill (for example budgeting or
savings); the service must not treat it as a new pillar. Shared rules live in WEE services called by
both channel adapters.

## Prerequisites

- Existing WEE grants and reporting package, enrolment services, referrals, people/assignee and
  partner-institution services, audit write path, and global HTTP CRUD authorization.
- Existing schema tables `skilling_training_enrollments` and `skilling_training_attendance`.
- The existing mobile contract's training form mappings and portal contract's training business
  rules, subject to the ownership and contract decisions below.

## Routes and records

- Portal: `GET/POST /pillars/wee/training-enrollments` and `GET/PATCH
  /pillars/wee/training-enrollments/:id`.
- Field: implement `SKILLING_TRAINING_PLACEMENT` and `SKILLING_ATTENDANCE` against a WEE enrolment,
  retaining the form codes. A placement is accepted only at the WEE `FINANCIAL_LITERACY` stage.
- Placement and attendance rows remain in their existing WEE-owned tables; they are not new
  standalone pillar records.

## Decided design

- Place implementation in the direct role packages of `pillars.wee`, not
  `platform.skilling` or a new pillar package.
- Validate the enrolment belongs to WEE. Do not create a SKILLING pipeline, stage, enrolment or
  pillar-specific authorization check.
- Retire the standalone SKILLING pillar from new operations and references. Permanently delete its
  standalone enrolments and dependent training, attendance, stage-event and referral history; retain
  shared participants, WEE enrolments and audit logs. Reclassify shared activity types, sessions and
  attendance tagged SKILLING as WEE. Keep existing pillar metadata only if required to satisfy
  foreign keys, and make it inactive.
- Preserve the portal and field training validations: a live placement is unique per enrolment;
  attendance references its placement and has a unique week; an ongoing trainee has no completion
  date, work status or workstation; completion/drop-out requires a valid completion date. Do not
  collect or store a stipend or salary for training.
- Accept all existing pathway codes (`TVET`, `APPRENTICESHIP`, `SHORT_COURSE`, `COMMUNITY_CENTER`,
  `LIFE_SKILLS`) so neither client's existing option is lost.
- Remove the grant recommendation from placement. Grant applications continue through the existing
  WEE grant-application workflow; do not create a WEE-to-WEE referral.
- Do not add a separate `DAYS_ATTENDED` enrolment progress metric; retain WEE's existing
  `TRAINING_MODULES` progress.
- Keep field writes replay-safe through `clientId`, use existing partner institution/trainer lookup
  services, and audit each successful write in the same transaction.
- Drop the existing `monthly_salary` column and its seed values with a hand-run SQL change.

## Done when

- Portal and field adapters use WEE enrolments and share the same training services.
- Placement and attendance rules, duplicate handling, field replay, audit behavior, and route
  authorization have named tests.
- No standalone SKILLING pillar, pipeline or enrolment is available for new use; legacy standalone
  enrolment history is removed as described above. Module-boundary tests pass.
- `docs/backend-modules-plan.md`, the portal contract, the mobile contract and the canonical schema
  describe the same WEE ownership and route/form behavior.

## Decisions

- Training and skills are WEE functionality, not a standalone pillar. New field records use WEE
  enrolments and the `FINANCIAL_LITERACY` stage; their existing `SKILLING_*` form codes remain.
- The portal uses named WEE resource routes, consistent with the VAWG resource routes, rather than
  the legacy `?table=` adapter.
- Do not collect `monthlyStipend` or `monthly_salary`; remove the salary column and stored/seed data.
- Remove `recommendForWeeGrant` from the placement flow. Use the existing WEE grant-application
  workflow instead.
- Permanently delete standalone SKILLING enrolments and their dependent domain history, while
  preserving participants, shared WEE enrolments and audit logs. Reclassify shared SKILLING activity
  types, sessions and attendance under WEE.
- Accept all five pathway codes supported across the current portal and mobile contracts. Retain the
  existing `TRAINING_MODULES` progress only; omit the old banded attendance sum metric.

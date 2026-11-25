# Module brief: `wros`

**Package ownership.** `pillars.wros` owns assessment instruments, criteria, organisation
assessments, scores and document checks. `platform.participants` owns organisations and their
due-diligence status; `platform.documents` owns document metadata; `platform.projects` owns donors.
Use those modules' public services only.

Sources: `docs/backend-modules-plan.md` §18, `docs/portal-api-contract.md` (Authorization,
Organisations, Form options, Assessments, data models and permission codes), and `docs/creaw.sql`.

## Goal

Implement the portal-only WRO assessment surface at `/assessments`: read and create organisation
assessments, record criterion scores and document checks, update proposed and overall
recommendations, attach/read documents through the documents module, and keep the organisation's
due-diligence status and date synchronized through the participants module.

## Prerequisites

- `platform.participants` organisation query/update services, including a public operation for
  assessments to update `due_diligence_status`.
- `platform.documents` document query/capture services for `organisation_assessment` owners.
- `platform.projects` donor query/snapshot service, if donor details are returned in assessments.
- Existing reference/form-options support and the seeded WRO assessment instruments and criteria.
- `platform.usermanagement.service.access.PermissionEvaluator`, `platform.audit.write`, and shared
  list, exception and mapping patterns.

## Routes

Implement the portal contract exactly:

- `GET /assessments?include=scores,checks`: paginated assessment list.
- `GET /assessments/:id?include=scores,checks,documents`: assessment detail and requested includes.
- `GET /pillars/wros/form-options?form=assessment`: active organisations, instruments and criteria.
- `POST /assessments`: create an assessment with `organisation_id`, `instrument_id`,
  optional `section_comments` and `proposed_recommendation`.
- `POST /assessments?table=organisation_assessment_score`: add one score per assessment/criterion.
- `POST /assessments?table=assessment_document_check`: add a `not_obtained` document check.
- `PATCH /assessments/:id`: update `proposed_recommendation` or `overall_recommendation`.
- `POST /assessments?table=document`: capture document metadata through `platform.documents`.
- `PATCH /assessments/:checkId?table=assessment_document_check`: link a document belonging to the
  same assessment and mark the check `obtained`.

Responses, filters, pagination, status codes, and payload shapes must follow the portal contract.
The API uses the logical table names; persistence uses the five `wros_assessment_*` tables.

## Decided design

- No schema change: map the five assessment tables exactly as defined in `docs/creaw.sql`.
- Instruments and criteria are seeded reference data; do not add uncontracted CRUD routes.
- Assessments belong to an organisation in the WROs pillar. For routes without a pillar in the path,
  authorize/narrow the organisation row using its WRO pillar assignment; inaccessible rows return
  404 and creating in an unwritable pillar returns 403.
- Use one module-private entity/repository per owned table. Do not access participant, donor, or
  document repositories/entities directly.
- Assessment detail includes expose criterion label/max score as `criterion_label` and
  `criterion_max`; `organisation_due_diligence` is derived from the organisation's owned fields.
- Keep `proposed_recommendation` separate from `overall_recommendation`; preserve
  `status_description` for the assessment status reason.
- Preserve `PATCH /assessments/:id` for both recommendation fields as the user-approved contract
  decision; updating `overall_recommendation` uses `RECORD_UPDATE`.
- On assessment creation, set the organisation's `due_diligence_status` to `IN_PROGRESS`; when an
  `overall_recommendation` is recorded, set it to `PASSED`. Do not write
  `due_diligence_date`.
- The approver recording `overall_recommendation` must differ from `recorded_by`.
- Validate a score against its criterion's `max_score` and the instrument scoring scale where
  present; a criterion must belong to the assessment's instrument. No score-correction route is
  contracted.
- Each successful write is one transaction. Each changed entity produces exactly one audit row
  through the entity listener; assessment creation and final recommendation may each also update the
  linked organisation's due-diligence status, producing its own audit row in the same transaction.
  Write operations are `@Auditable`; document capture follows the documents module's audit behavior.
- No field-app routes, CSV export, new integrations or speculative abstractions.

## Done when

- Every contracted route, query/include and payload is implemented with strict validation and
  contract error responses.
- Scores are unique per assessment and criterion; referenced criteria belong to the assessment's
  instrument; document links cannot cross assessment ownership.
- Proposed and overall recommendations remain distinct; only `due_diligence_status` is updated by
  the WRO assessment workflow; `due_diligence_date` remains untouched.
- WRO row-level authorization, global HTTP method gates and audit behavior are covered by tests.
- Each acceptance criterion has named Mockito service tests and `@WebMvcTest` controller tests.
- `./gradlew build` and the full suite pass.
- Report plainly that Mockito-only tests do not verify JPQL, database uniqueness/collation,
  Hibernate audit-listener behavior or transactional rollback.

## What to raise

- The portal mock is not present in this backend repository; implementation follows the written
  portal contract and the user-approved decisions above.
- Real database behavior for the unique assessment/criterion key and Hibernate audit listener
  remains unverified under the repository's Mockito-only test approach.

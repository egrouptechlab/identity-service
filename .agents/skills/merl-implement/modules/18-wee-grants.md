# Module brief 18: WEE grants, BDS visits and graduations

Status: **built 2026-10-29.**

Plan module 16 (`wee`), the part not yet built. Grant reports (brief 12) and skills training
(brief 17) are already in `pillars.wee`.

Sources: `docs/backend-modules-plan.md` (16. `wee`), `docs/portal-api-contract.md` (Grants —
`/grants`; Grants, projects and reporting tables), `docs/mobile-api-contract.md`
(`WEE_GRANT_APPLICATION`, `WEE_BDS_VISIT`, `WEE_GRADUATION`; Open questions: Grant project and
type), `docs/authorization-design.md` and `docs/creaw.sql`.

## Goal

The WEE grant lifecycle on the portal (an application signed off in three steps by different
people, the award it creates, and its payments), and the three WEE field forms through the existing
WEE records route. A BDS visit can recommend graduation; the pillar lead approves it; the app then
records the graduation.

## Prerequisites (all built)

- `pillars.wee.model` entities for applications, awards, disbursements and grant reports.
- The WEE field records route `POST /field/participants/:id/enrolments/WEE/records`, which
  dispatches by `formCode` (`TrainingFieldRecordController`).
- Enrolment (`StageEngine`, live enrolments), participants, projects (`ProjectService`), documents,
  route permissions with approval-step routes, and pillar-scoped grants.

## Routes

The approval steps get their own routes (decided 2026-10-29, authorization design step 5), and no
route names a table (standing rule), so this module changes the contract's `PATCH /grants/:id
{status}` and `?table=` routes as below. Every route under `/grants` belongs to the WEE pillar.

| Route | Body | Code (WEE) |
| --- | --- | --- |
| GET `/grants` | list params, `status`, `projectId`, `facet=status` | `RECORD_READ` |
| GET `/grants/:id?include=award,disbursements,reports,documents` | — | `RECORD_READ` |
| GET `/grants/:id?signoffs=true` | — | `RECORD_READ` |
| POST `/grants` | `{ projectId, participantId or organisationId, requestedAmount, notes? }` | `RECORD_WRITE` |
| POST `/grants/:id/prepare`, `/review`, `/approve` | — | `GRANT_PREPARE`, `GRANT_REVIEW`, `GRANT_APPROVE` |
| POST `/grants/:id/decline` | `{ reason }` | the next step's code |
| POST `/grants/:id/send-back` | `{ reason }` | the current step's code |
| PATCH `/grants/:id/award` | `{ amountAwarded?, businessSector?, contractStart?, contractEnd? }` | `GRANT_APPROVE` |
| POST `/grants/:id/disbursements` | `{ amount, disbursementDate, notes? }` | `RECORD_WRITE` |
| PATCH `/grants/:id/disbursements/:disbursementId` | the same fields | `RECORD_UPDATE` |
| GET `/pillars/wee/graduations` | list params, `graduationStatus` | `RECORD_READ` |
| GET `/pillars/wee/graduations/:id` | — | `RECORD_READ` |
| POST `/pillars/wee/graduations/:id/approve` | — | `GRADUATION_APPROVE` |
| POST `/pillars/wee/graduations/:id/reject` | `{ reason }` | `GRADUATION_APPROVE` |

Field forms on the existing WEE records route: `WEE_GRANT_APPLICATION`, `WEE_BDS_VISIT`,
`WEE_GRADUATION`.

## Decided design

- **Sign-off** (portal contract, Sign-off workflow): `ACTIVE` → `PREPARED` → `REVIEWED` →
  `APPROVED`, one step at a time; `DECLINED` is final and possible before `APPROVED`. A portal
  application may start at `PREPARED`, counting its creator as the preparer.
- **Maker-checker:** whoever prepared can't review; neither the preparer nor the reviewer can approve
  or decline a later step (403).
- **Approval** creates the award for `requested_amount` in the same transaction. Awards can't be
  created directly or moved.
- **Sending back** needs a reason, and is refused (422) once payments or submitted reports exist. It
  soft-deletes the award and its report periods.
- **Award amount** is > 0, ≤ the requested amount, and ≥ the total paid.
- **Payments** need an approved application, an amount > 0, and a total ≤ the award. A payment can't
  move to another award.
- **Field application:**
  - It enters at `ACTIVE`, replays by `clientId`, and refuses a second live application (422
    `DUPLICATE`).
  - The app sends `projectId`, which must be an active WEE project (422 otherwise).
  - It advances the enrolment to `GRANT_APPLICATION`.
- **No grant type or disbursement mode** (decided 2026-10-29): `wee_grants.grant_type` and
  `disbursement_mode` are dropped, along with the `WEE_DISBURSEMENT_MODE` list.
- **Sign-off columns** (decided 2026-10-29): `wee_grants` gets `prepared_by`, `prepared_at`,
  `reviewed_by`, `reviewed_at`, `approved_by` and `approved_at`, which maker-checker reads. The
  audit log still serves the `?signoffs=true` history.
- **BDS visit:**
  - The server numbers each visit per enrolment, links the enrolment's award, and works out
    `next_follow_up_date` from the interval.
  - Visits replay by `clientId`.
  - `recommendForGraduation` creates or reopens the graduation as the mobile contract says.
- **Graduation:**
  - A pillar lead approves or rejects it on the portal, and the recommender can't approve their own
    recommendation (403).
  - `WEE_GRADUATION` is refused with 422 `FORM_LOCKED` until the graduation is `APPROVED`; saving
    sets `GRADUATED` with the exit details the mobile contract lists (`businessStatusAtExit`,
    `monthlyRevenueAtExit`, …) and the required `GRADUATION_CERTIFICATE` document.
- **Pillar scoping and permissions:**
  - All of this is WEE, so the routes check WEE codes.
  - A participant's applications also follow the participant's visibility.
- **Codes in code:**
  - New enums (stored and sent UPPER_SNAKE, with no CHECK value lists): `GrantLifecycleStatus`,
    `BdsSupportType`, `BusinessStatus`, `RevenueTrend`, `GrantUtilisation`, `FollowUpInterval` and
    `GraduationStatus`.
  - The `application.yml` lists for these move to `/references`, served from the enums.
- **Fix:** `WeeGrantAward` maps a `sector_id` column that the schema doesn't have. It becomes
  `business_sector` (a `BusinessSector` code), as the schema and plan say.
- **Schema SQL** (`docs/sql/2026-10-29-wee-grants.sql`, appended to `docs/creaw.sql`):
  - drops `grant_type` and `disbursement_mode`;
  - adds the sign-off columns, back-filling none (old applications have no recorded signers);
  - upper-cases `grant_lifecycle_status`.

## Not in this module

- `?pack=true`: it needs file storage, which no module has yet.
- `view=recommended`: the plan names it, but no contract defines it.
- Moving grant reports off `?table=grant_report`: built, so it's left as is; raise it separately.
- A portal list of BDS visits: none is in the contract.

## Done when

- Each sign-off step works only from the step before it, only for its own code (403 otherwise), and
  never by the same person twice (403).
- Approval creates exactly one award; decline and send-back follow their rules and their codes.
- Award and payment amounts keep `paid ≤ award ≤ requested` (422 otherwise).
- A field application lands at `ACTIVE`; a replay returns it unchanged, and a second live application
  is a 422.
- A BDS visit numbers itself and links the award. A recommendation creates, leaves or reopens the
  graduation as specified. Approval and rejection need `GRADUATION_APPROVE` for WEE, and the
  recommender can't approve.
- `WEE_GRADUATION` is locked until approval, then graduates the participant.
- Every write is audited; the routes are in the route table (coverage test); `/references` serves
  the new enum lists.

## Decisions (2026-10-29)

- The field app sends `projectId` with `WEE_GRANT_APPLICATION`.
- No grant type and no disbursement mode: both columns and the list are removed.
- Maker-checker reads new sign-off columns on `wee_grants`.
- Graduation: the form's exit details and certificate stay as the mobile contract has them; no schema change.

## Still open

- **Route changes.** The routes above replace `PATCH /grants/:id {status}` and the `?table=` award
  and payment routes; the portal team needs the list. The mobile contract changes too: `projectId`
  is added, and `disbursementMode` is dropped.

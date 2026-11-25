# Module brief 14: `referrals` (moving participants between pillars and to partners)

**Package ownership.** `platform.referrals`; existing field controllers remain in this module.

Plan: *Modules → 14. `referrals`* (tier 3, core flow). Contracts: portal *Referrals — `/referrals`*,
*Data models* (`referral`); mobile *Referrals*. Schema: `referral`.

## Goal

A participant enrolled in one pillar is referred on: to another CREAW pillar (internal, into that
pillar's project) or to a partner institution (external). Field staff refer from the app; the portal
refers, edits the reason, and is the only place a referral is answered. Accepting an internal referral
enrols the participant in the destination pillar. One create service serves both clients.

## Prerequisites

- Built: `enrolment` (the origin enrolment, its pillar and current stage; enrolling on accept),
  `participants` (names and summaries), `people` (partner institutions), `pillar`, `usermanagement`
  (`PermissionEvaluator`, `UserDirectoryService` for `referredBy` / `respondedBy` names), the audit write path.
- Seeded: 8 referrals, 5 projects (one per pillar); effective permissions are global CRUD only.
- Needed from `projects`: a project's pillar, its name, and a pillar's default project. `projects` has
  only donors so far, so this module adds the `Project` entity and a read service there (decision 5).

## Routes

| Route | Permission | Notes |
| --- | --- | --- |
| `GET /referrals` | `READ` | Paged; `search`, `status`, `facet=status`; optional client-supplied pillar filters |
| `GET /referrals/:id` | `READ` | 404 when missing |
| `POST /referrals` | `WRITE` | One destination: `toProjectId` (internal) or `toPartnerInstitutionId` (external) |
| `PATCH /referrals/:id` | `UPDATE` | Edit `triggerReason` / `notes` of a `NEW` referral |
| Accept, decline, withdraw | `WRITE` | Workflow/body validation permits only valid transitions from `NEW`; see decision 3 for routes |
| Origins and destinations catalogs | `READ` | See decision 3 for the routes |
| `POST /field/referrals` | `WRITE` | `NewReferral`; 201, 200 on a `clientId` replay; 422 `REFERRAL_ACTIVE`, `NOT_ENROLLED` |
| `GET /field/participants/:id/referrals` | `READ` | Newest first; `status` mapped `NEW` → `PENDING`, `DECLINED` → `REJECTED` |

## Decided design

- **Statuses** in a `ReferralStatus` enum (`NEW`, `ACCEPTED`, `DECLINED`, `WITHDRAWN`), stored in the
  row's `status` column as the schema says. Only a `NEW` referral changes; `responded_by` / `responded_at`
  are set on accept, decline and withdraw.
- **Creating** (`ReferralCreateService`), one transaction for both clients: the origin enrolment must be
  the participant's live enrolment in `fromPillarId` (app: none → 422 `NOT_ENROLLED`); `from_stage_id` =
  its current stage; exactly one destination; `toProjectId` must belong to `toPillarId`, defaulting to the
  pillar's project; one active referral per participant → 422 `REFERRAL_ACTIVE`; `referred_by/at`.
- **Lifecycle split by step**: `ReferralCreateService`, `ReferralResponseService` (accept, decline,
  withdraw), `ReferralUpdateService` (reason and notes), `ReferralQueryService` (lists, one, catalogs).
- **Accepting** an internal referral enrols the participant in `toPillarId` with `entryCategory:
  "Referral intake"` unless already enrolled, through a new `enrolment` method, in the same transaction.
- **Names on read**: participant name, pillar names, destination name and label, `referredBy` and
  `respondedBy` names from the columns (not from audit entries: the columns exist now).
- **camelCase JSON**, Lombok DTOs, mappers build rows, small methods, as `enrolment`.
- WEE skills training does not create referrals to WEE; grant applications use the WEE grant workflow.

## Done when

- Both clients create through one service with every rule above, each refusal tested.
- Accept, decline and withdraw work only from `NEW`, under their permissions; accepting enrols once.
- Global `READ` exposes referrals across all pillars. Pillar fields and filters describe or narrow
  the domain query; they do not scope authorization.
- The field app sees `PENDING` / `REJECTED`; a replayed `clientId` returns the same referral.
- `ModuleBoundariesTest` stays green.

## Decisions (2026-10-28, approved)

1. **Only a `NEW` referral is active.** It blocks another referral of the same participant (422
   `REFERRAL_ACTIVE`); once accepted, declined or withdrawn, the participant can be referred again.
2. **Referrals are shown in full** to callers who may view the from- or the to-pillar, as the contract says.
3. **Routes:** `GET /referrals/origins` and `GET /referrals/destinations` replace `?catalog=`;
   `PATCH /referrals/:id` edits `triggerReason` and `notes`; `POST /referrals/:id/accept`, `/decline` and
   `/withdraw` (each with optional `notes`) answer it.
4. **No same-pillar referrals:** `toPillarId` equal to `fromPillarId` → 422 on both clients, external ones
   included. Seed referral 1 (VAWG → VAWG, external) stays as data.
5. **Default project:** the destination pillar's oldest active project (lowest id); none → 422. A
   `toProjectId` sent by the portal must be an active project of `toPillarId`.

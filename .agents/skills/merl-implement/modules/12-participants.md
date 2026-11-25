# Module brief 12: `participants` (the participant registry and organisations)

**Package ownership.** `platform.participants`; existing field controllers remain in this module.

Plan: *Modules → 12. `participants`* (tier 3, core flow). Contracts: portal *Participants —
`/participants`*, *List query parameters* (facets, location filter), *Redaction*, *Data models*
(`participant`, `organisation`); mobile *Participants*, *Sensitive values*. Schema:
`participant`, `organisation`.

## Goal

A person is registered once, organisation-wide, and then enrolled in pillars. Field staff register
from the app and the portal keeps the registry; both go through one registration service. Search and
duplicate checks look across the whole organisation, so nobody is registered twice. Global `READ`
also exposes participant and organisation records across pillars, including VAWG survivors; this is
an accepted consequence of the global CRUD model, not a pillar-scoped visibility policy.
Organisations (WROs) are the other kind of beneficiary and live here too.

## Prerequisites

- Built: `usermanagement` (`PermissionEvaluator`, `UserDirectoryService` for `registered_by` names),
  `location` (wards and counties), `documents` (`DocumentCaptureService` for the consent form),
  `pillar`, `reference` (the `GENDER`, `AGE_BRACKET` and `ID_TYPE` lists), the audit write path.
- Seeded: 10 participants, 4 organisations; effective grants are only `READ`, `WRITE`, `UPDATE`
  and `DELETE`.
- Needed from `enrolment` (module 13): which pillars a participant is enrolled in, through the
  `ParticipantEnrolments` interface (decision 1).

## Routes

| Route | Permission | Notes |
| --- | --- | --- |
| `GET /participants` | `READ` | Paged; `search`, `status`, `personWithDisability`, `refugee`, location filter (`countyId`, `subCountyId`, `wardId`), `facet=status,personWithDisability,refugee` |
| `GET /participants/:id` | `READ` | The record drawer; pillar ids are not an authorization scope |
| `POST /participants` | `WRITE` | Registers. `enrolInPillarId` (decision 2) comes with `enrolment` |
| `PATCH /participants/:id` | `UPDATE` (`DELETE` too when soft-deleting) | Everyday and identity fields follow the same method gate |
| `POST /field/participants` | `WRITE` | `RegisterParticipant`; 201, or 200 with the same row on a `clientId` replay |
| `GET /field/participants` | `READ` | `search` (name, CREAW ID, ID number, phone), `notEnrolledIn=<pillar>` is a query filter, paging; `ParticipantSummary` only |
| `GET /field/participants/duplicates` | `READ` | `identifier` (4+ characters); `DuplicateMatch[]` with `matchedOn` |
| `GET /field/participants/:id` | `READ` | `Participant`, phone and ID number masked, with enrolment metadata |
| `GET /organisations`, `GET /organisations/:id` | `READ` | Paged; `search`, `status`, location filter |
| `POST /organisations` | `WRITE` | Creates an organisation |
| `PATCH /organisations/:id` | `UPDATE` (`DELETE` too when soft-deleting) | Due diligence fields are not writable here: `wros` sets them through this module |

## Decided design

- **One registration service** (`ParticipantRegistrationService`), used by the portal and the field
  controller. In one transaction: validate, check the ID number is free (ignoring case, in the
  service, since the column has only a plain index), save, set `creaw_id = 'C-' + (11011400 + id)`,
  attach the consent documents through `DocumentCaptureService`, and write the audit `CREATE`.
- **Replays.** `sync_ref` (the app's `clientId`) is unique. A second POST with the same `clientId`
  returns the existing row with 200 and changes nothing.
- **Field rules** (mobile contract): consent `captured` must be `true` (422 otherwise);
  `ageBracket` is required and must agree with `dateOfBirth` when both are given; `NO_ID` needs no
  number, every other type needs one; the phone follows `ValidationPatterns.CONTACT_PHONE` and a
  masked value is refused; the ward must be active; `registered_by` is the signed-in user.
- **Upper-case codes**, stored as sent (`FEMALE`, `NATIONAL_ID`, `NO_ID`, `NGO`, `NOT_STARTED`),
  per the standing rule. `docs/sql/` gets a migration that upper-cases the existing `gender`,
  `id_number_type` (`none` → `NO_ID`), `legal_form` and `due_diligence_status` values, and
  the contracts drop "stored lower-case" and "stored `none`". `gender`, `id_number_type` and
  `age_bracket` are checked against their `merl.*` lists. `legal_form` and `due_diligence_status`
  become enums.
- **One global PATCH gate**: every participant field requires `UPDATE`; sensitive values remain
  masked in responses regardless of the caller's grant. Re-saving a participant's own ID number is
  fine; another participant's → 422 `DUPLICATE`.
- **Search and duplicates never reveal pillars.** `ParticipantSummary` and `DuplicateMatch` carry no
  pillar, stage or enrolment field. Duplicates match the exact CREAW ID, the exact ID number ignoring
  case, or the phone after normalising `+254` and `0`. The response is the same whether a match is a
  VAWG survivor or not.
- **Sensitive values.** The phone and ID number are masked in every response; nothing is revealed.
  Audit rows redact them, as the contract's Redaction section does for `phone`, `id_number`, names and
  `date_of_birth`.
- **Facets** are built for this list only: one grouped count per facet field, each ignoring its own
  filter, returned with the page. They move into the shared list engine at their second use.
- **Derived fields** on read: `full_name, ward_name, county_id, county_name`, plus `pillar_codes`
  and `enrollment_count` from `enrolment` (decision 1). The curriculum fields
  (`curriculum_done`, `curriculum_total`, `curriculum_last_attended`, `curriculum_behind`,
  `include=curriculum,curriculum_milestones`) and `current_stage_name` wait for `programmes` and
  `enrolment`.
- **Services split by job:** `ParticipantRegistrationService`, `ParticipantUpdateService`,
  `ParticipantQueryService` (lists, get, facets), `ParticipantSearchService` (field search and
  duplicates), `OrganisationQueryService` and `OrganisationUpdateService`. `participants` exposes
  `requireParticipant(id)` and `setDueDiligence(organisationId, status, date)` for `enrolment` and
  `wros`.

## Done when

- Both channels register through the same service: an ID number used by anyone else → 422
  `DUPLICATE`; `creaw_id` is set in the same transaction; a `clientId` replay returns 200 with the same
  row; no consent → 422; a masked phone → 422; an inactive ward → 422.
- The portal list pages, filters (status, flags, location, search) and returns the three facets,
  each ignoring its own filter.
- Field search and duplicates return summaries only, with no unnecessary enrolment details.
- `READ` exposes cross-pillar records by design; caller-supplied filters narrow results but do not
  authorize them. This includes VAWG/survivor records.
- Organisations list, get, create and update under global CRUD method gates; due diligence isn't
  writable through these routes.
- Every write has one audit row, with phone, ID number, names and date of birth redacted.
- `ModuleBoundariesTest` stays green.

## Built (2026-10-28), to the rules set that day

- **Lombok DTOs, camelCase JSON**, no `@JsonNaming`; records only for small values (`ConsentDto`, `DuplicateMatchDto`).
- **Masked, never revealed.** Mappers mask the phone and ID number on every response; the reveal route and the `sensitive` array were dropped.
- **Documents carry a `fileUrl`**: the app uploads the file; entries that aren't deferred are saved `UPLOADED` with it.
- **Gender, ID type and age bracket are enums** in `platform.participants.model`, listed in `/references` from the enums.
- Services: `ParticipantRegistrationService`, `ParticipantUpdateService`, `ParticipantQueryService`, `ParticipantFieldService`, with `ParticipantAccess` (who may see or change a participant), `ParticipantDetailsValidator` and `ParticipantRegistrySpecifications`; `OrganisationQueryService` and `OrganisationUpdateService`.
- **Not yet:** `enrolInPillarId`, `include=enrollments`, the curriculum fields and `currentStageName` (with `enrolment` and `programmes`); the cross-module calls for `wros` (`setDueDiligence`), added when `wros` is built.

## Decisions (2026-10-28, approved)

1. **Enrolments through an interface.** `participants` declares `ParticipantEnrolments` (the pillar
   ids a participant is live in, by participant), as `PillarDirectory` works, and `enrolment`
   implements it. These ids supply domain display and filtering, never authorization scope.
2. **One portal call registers and enrols.** `POST /participants` takes an optional
   `enrol_in_pillar_id` in the body, replacing `?pillarId=&enroll=true`. Registration and enrolment
   run in one transaction; the enrolling part is built with `enrolment`.
3. **`/organisations`** is its own resource, replacing `?table=organisation`; WRO context is domain
   data, not an authorization scope.
   The portal's two-call WRO registration (the organisation, then its enrolment) stays.
4. **Codes go upper-case.** A hand-run migration upper-cases `participant.gender`,
   `participant.id_number_type` (`none` → `NO_ID`), `organisation.legal_form` and
   `organisation.due_diligence_status`, and both contracts are updated to match.

## Raise these; don't decide them alone

- The labels and values of `legal_form` and `due_diligence_status` beyond the seeded `NGO`,
  `PASSED` and `IN_PROGRESS` (the contract names `not_started`); the enums start from the contract
  and the seed.

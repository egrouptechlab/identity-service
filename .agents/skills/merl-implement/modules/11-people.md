# Module brief 11: `people` (partner professionals and the assignee lists)

**Package ownership.** `platform.people`.

Plan: *Modules → 11. `people`* (tier 2, foundation). Contracts: portal *Partner professionals —
`/admin/professionals`* and *Assignees*; mobile *Assignees* (`PersonPick`). Schema:
`partner_professional`, `partner_profession_service` (and `partner_institution`, already built).

## Goal

Directory managers keep the directory of partner professionals (counsellors, advocates, trainers,
facilitators, mediators) and the services they offer. Every form that names a person (a counsellor,
an advocate, a facilitator, a mediator) chooses from one shared assignee route, for the portal
and the field app alike, and the record modules check each choice through `requireAssignable`.

## Prerequisites

- Built: `PartnerInstitution` (this module), `usermanagement` (users and role assignments),
  `pillar` (`PillarService`), `location`, the audit write path.
- Seeded: 5 professionals and 5 `partner_profession_service` rows; the four global CRUD codes and
  the staff roles `COUNSELLOR`, `TRAINER`, `YOUTH_FACILITATOR`,
  `LEGAL_OFFICER` and `MEDIATOR`.

## Routes

| Route | Permission | Notes |
| --- | --- | --- |
| `GET /admin/professionals` | `READ` | Paged; `search`, `status`, `profession_type` |
| `GET /admin/professionals/:id` | `READ` | One professional with its services |
| `POST /admin/professionals` | `WRITE` | `{ first_name, middle_name?, last_name, profession_type, service_description?, affiliated_institution_id?, phone_number?, email?, notes?, status? }` |
| `PATCH /admin/professionals/:id` | `UPDATE` | Same writable fields; soft-delete, if exposed, also needs `DELETE` |
| `GET /pillars/:pillar/assignees/:role` | `READ` | `:role` is `facilitators`, `trainers`, `counsellors`, `advocates` or `mediators`; `:pillar` a domain filter; `search`, `page`, `pageSize` |

Contacts are returned in full to any `READ` holder; audit rows redact them. Assignee lists return
names only, never contact details. This global visibility intentionally has no pillar privacy boundary.

## Decided design

- **Professionals.** `PartnerProfessionalQueryService` (list, get) and `PartnerProfessionalUpdateService` (create,
  update). Rules (portal contract): phone `^[0-9+\-() ]{3,30}$`, a valid email, a masked value (one
  containing `*` or `•`) → 422; the institution must be an active partner institution; `status`
  `ACTIVE` or `INACTIVE`.
- **`ProfessionType`** enum, stored and sent upper-case (`COUNSELLOR`, `NURSE`, `TRAINER`, `ADVOCATE`,
  `FACILITATOR`, `MEDIATOR`, `OTHER`). The seed's lower-case values are upper-cased by a migration.
- **`partner_profession_service`** rows are read to decide who can be an advocate or mediator (`LEGAL`, `MEDIATION`) and returned with a
  professional. Their codes are already upper-case (the `PROFESSION_SERVICE` config list).
- **Assignees.** `AssigneeService.listAssignees(pillar, role, filters)` and
  `requireAssignable(field, pillarId, role, kind, id)`: one definition per role (staff roles and
  which professionals), as the contract's table lists them. `AssigneeRole` carries each role's
  staff roles; staff are the active holders of one of its roles at the pillar or for all pillars,
  read from `usermanagement`. `detail` is the user's `title` (else
  `"CREAW staff"`) or the professional's type plus `· <institution>`. Staff first, then professionals, each
  by name. Without `pageSize` the whole list is one page.
- **`usermanagement`** gains the reads the assignee lists need (active holders of any of a set of roles at a
  pillar, by name search), returning names and titles only.

## Done when

- The directory lists, gets, creates and updates professionals behind global HTTP CRUD gates, refusing a bad
  phone or email, a masked value, an unknown type and an inactive institution.
- Each role's list returns the right people for its permission, staff before professionals, names only, as
  one page without `pageSize` and paged with it, filtered by `search`.
- `requireAssignable` refuses a person outside the role's list (422).
- `ModuleBoundariesTest` stays green.

## Decisions (2026-10-27, approved)

1. **Each role is a sub-resource:** `GET /pillars/:pillar/assignees/{facilitators|trainers|counsellors|advocates|mediators}`,
   replacing `?table=<x>_option`. The portal and the app change their calls.
2. **No workload or derived counts yet.** The directory ships without `sessions_count`,
   `counselling_count`, `trainees_count`, `cases_count` and `include=workload`. When the session,
   counselling, training and legal-case modules are built, `people` declares one interface for the
   counts and they implement it, as `PillarDirectory` works.
3. **Mediators.** `ProfessionType` gains `MEDIATOR`, so the seeded mediator stays valid.
4. **Staff are listed by user role** (2026-10-27): facilitators `YOUTH_FACILITATOR` or `TRAINER`, trainers
   `TRAINER`, counsellors `COUNSELLOR`, advocates `LEGAL_OFFICER`, mediators `MEDIATOR`. The route's
   global `READ` gate decides who may open a list.
5. **`provider_service` is renamed `partner_profession_service`** in the database; the entity is
   `PartnerProfessionService`.
6. **External providers become partner professionals** (2026-10-28), in the database, the code and
   the API: `partner_professional` (`PartnerProfessional`, `ProfessionType`, `profession_type`), the
   `*_professional_id` links, `/admin/professionals`, global CRUD gates, assignee `kind`
   `PROFESSIONAL` and the `PROFESSION_SERVICE` list (`docs/sql/2026-10-28-rename-external-provider.sql`).
7. **Pickers become assignees** (2026-10-28): the route is `/pillars/:pillar/assignees/:role`,
   and the code is `AssigneeRole`, `AssigneeService` (`listAssignees`, `requireAssignable`),
   `AssigneeController`, `AssigneeMapper` and `AssigneeResponseDto`. "Picker" named the screen
   widget, and "eligible people" didn't say what for: these are the people a record can be
   assigned to in a role.

## Raise these; don't decide them alone

- Which assignment metadata should determine whether staff appear in a pillar-specific assignee list.

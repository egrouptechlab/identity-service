# Module brief 04: reference data and lookup management (`pillar`, `location`, `reference` and the lookups)

**Package ownership.** `platform.reference` aggregates references; lookup metadata remains with its owning module, including `platform.pillar` and `platform.location`.

Plan: *Modules → 6. `pillar`, 7. `location`, 20. `reference`*, and the lookup bullets of `people`,
`projects`, `vawg`, `wee` and `programmes`. Contracts: mobile *Reference data*
(`GET /references`, the full definition); portal *GET `/references`*, *Lookups*, *Reference data
(lookups)*, *Unique keys*, *Reference names on read*.

## Goal

Both clients read all reference data from one shared route, `GET /references`, and the backend alone
decides what goes in it. The portal manages each lookup through its own resource route, in the module
that owns it. The app drops its mock reference data.

## Prerequisites

- Phase 1 (identity) is done: `PermissionEvaluator`, `@Auditable`, `FiltersDto`, the envelope.
- Seeded tables in `docs/creaw.sql`: `pillar`, `county`, `sub_county`, `ward`, `donor`,
  `partner_institution`, `activity_type`,
  `activity_topic`, `pipeline_definition`, `stage_definition`, `document_requirement`.
- The app's config lists: `creaw-field-app/app/src/mock/assets/mock/reference.json`.

No schema change is needed.

## Routes

| Route | Permission | Notes |
| --- | --- | --- |
| `GET /references` | any signed-in user | `{ version, pillars, locations, lists, documentRequirements }`, the same for every caller |
| `GET /<resource>` | `READ` | Lookup management. Paged; `search`, `status`, the parent id (`county_id`, `sub_county_id`, `pillar_id`, `activity_type_id`), optional `includeDeleted=true` |
| `POST /<resource>` | `WRITE` | Writable columns per the contract table; 201 |
| `PATCH /<resource>/:id` | `UPDATE` (`DELETE` too when soft-deleting) | Writable columns + `status`, `is_deleted` |

| Resource | Owner | Table |
| --- | --- | --- |
| `/pillars` | `pillar` | `pillar` |
| `/counties`, `/sub-counties`, `/wards` | `location` | `county`, `sub_county`, `ward` |
| `/partner-institutions` | `people` | `partner_institution` |
| `/activity-types`, `/activity-topics` | `programmes` | `activity_type`, `activity_topic` (API `activity_type_id` ↔ `activity_type_id`) |
| `/donors` | `projects` | `donor` |

Routes name the resource, never the table (decided 2026-10-27: a client that names tables breaks when
one is renamed, and exposes the schema). Any other path is a 404.
No `format=csv` (decided 2026-10-25: the portal builds exports).

**There is no `GET /lookups?tables=…` and no `/field/reference`** (decided 2026-10-27). Clients
don't choose which reference tables to read, and there is no per-caller `denied` list.

## Decided design

- **Each table lives in the module that shows and uses it** (decided 2026-10-27, see the plan's
  *One owner per table*). The owner holds its entity, repository, mapper, DTOs, service and
  controller. One service and one controller per resource: `CaseTypeService` and
  `CaseTypeController`, and so on.
  - `pillar` and `location` are upstream modules many others point to. Each has a read service for
    other modules (`PillarService`, which also implements `PillarDirectory`; `LocationService`) and
    an admin service for its routes (`PillarAdminService`; `CountyAdminService`, `SubCountyAdminService`, `WardAdminService`).
  - Each catalogue owner's service also exposes `listOptions()`, its `/references` list.
  - `reference` owns no tables. `ReferenceService` builds the payload from the owners' services and
    the config lists, and works out `version`.
  - What every lookup shares: `shared.lookup.LookupRules` (uniqueness, fixed parents, status, codes,
    option numbering), `shared.dto.LookupFiltersDto` and `shared.dto.ReferenceListItemResponseDto`.
    Global HTTP CRUD gates replace endpoint-specific lookup permission checks.
- **What `/references` holds** (mobile contract, *Reference data*):
  - every pillar, with `field` set and its `stages` filled for pillars that have an active field
    pipeline;
  - the `locations` tree;
  - enum lists: `CASE_TYPE` (`pillars.vawg.model.CaseType`) and `BUSINESS_SECTOR` (`pillars.wee.model.BusinessSector`),
    replacing their tables on 2026-10-27;
  - table lists: `USER_ROLE`, `ACTIVITY_TYPE`, `ACTIVITY_TOPIC`,
    `DONOR`, `PARTNER_INSTITUTION`;
  - the config lists;
  - `documentRequirements`.

  Retired rows are included with `active: false`. Rows marked `is_deleted` are left out.
- **Rules** (portal contract, *Lookups*):
  - names are unique ignoring case, retired rows included → 422 `DUPLICATE` "Lookup name already
    exists"; the database's `ai_ci` keys back this up;
  - a parent id is fixed after create, and nothing is created (or reactivated) under an inactive
    parent;
  - a county or sub-county can't be deactivated or deleted while it has active children;
  - `pillar.code` is fixed after create;
  - pillar active status is validated for domain workflows and new role-assignment metadata; it never
    grants or revokes access through an assignment.
- **Derived names on lookup list reads:**
  - `county_name` (sub-county, partner institution);
  - `sub_county_name`, `county_id` and `county_name` (ward);
  - `pillar_name` (case type, activity type);
  - `activity_type_name` (topic);
  - `lead_user_name` (pillar).

  They resolve for retired rows too.
- **`version`** (opaque to clients): the first 16 hex of the SHA-256 of the rest of the payload.
  Editing a list in config changes it without a revision number to bump. (Changed during the build
  from `<newest updated_at>#<config hash>`: `updated_at` holds whole seconds, so two writes in one
  second would share a version.)
- **Config lists** are `merl.reference.lists.<LIST_CODE>` in `application.yml`. Each item is
  `{ code, label, order, active, parentCode? }`, seeded from the app's `reference.json`.
- **Audit:** every write is one `audit_logs` row through the entity listener. `entity_type` is the
  API table name (`activity_type_definition`, not `activity_type`), as the portal filters by it.

## Decisions (2026-10-27, approved)

1. **The module cycle:** `usermanagement` declares `PillarDirectory` (what it needs to know about
   pillars), and `platform.pillar.service.PillarService` implements it. `usermanagement` doesn't import
   `pillar`; `pillar` depends on `usermanagement` for permission checks and user names.
2. **`/references` is one shared route**, built in `reference`, and replaces both `/lookups?tables=`
   and `/field/reference`. It reads the read-only slices it needs from `pipeline` (pipeline and stage
   entities, `activePipeline`) and from `documents` (`document_requirement`) through their services,
   so neither `pipeline` nor `documents` may depend on `reference`.
3. **Every signed-in user gets the whole payload,** including donors and partner institutions.
   Reference data isn't sensitive, and one payload is simpler to cache and version.
4. **Codes** are generated from the name on create (UPPER_SNAKE, made unique) and stay fixed on
   rename. No contract change.

## Done when

- Each lookup table can be listed, created and edited under the rules above, with one audit row per
  write (portal contract, *Lookups*).
- `/references` returns every list the app's forms name (all codes in `reference.json`) and every
  list the portal's dropdowns and location filters need.
- Retiring a value returns it with `active: false` and changes `version`. Any lookup write
  changes `version`.
- `ModuleBoundariesTest` stays green.

## Raise these; don't decide them alone

- Lead-user rules for pillars beyond "an existing, enabled user" (e.g. must hold a role in the pillar).
- Adding anything to `/references` or removing anything from it, or changing the shape of its lists.
- Editing config lists at runtime (they are properties today, changed by a deploy).
- `pipeline` or `documents` needing something from `reference`. That would form a cycle, so the
  `/references` composition would have to move.

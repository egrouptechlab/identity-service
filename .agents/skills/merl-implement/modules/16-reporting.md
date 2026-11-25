# Module brief 16: `reporting`

**Integration and package ownership.** `platform.projects` owns project/donor persistence,
`platform.documents` owns document services, `platform.usermanagement` resolves the global CRUD
grants, `platform.audit.write` owns audit primitives, and `pillars.wee` owns WEE reports.
`reporting` composes public service DTOs.

**Package ownership.** Cross-pillar aggregation stays in top-level `reporting`; future dashboard reads belong here too. WEE grant reports remain pillar-owned; `reporting` must not absorb their persistence or rules. `shared` contains no reverse module dependencies.

Sources: `docs/backend-modules-plan.md` (module map and §16), `docs/portal-api-contract.md` (Grants, projects, donors, assessments and reports; authorization, audit and data model rules), and `docs/creaw.sql`.

## Goal

Implement the portal reporting surface for projects, donors, narrative reports and the combined narrative/grant reporting calendar. Reuse shared permission checks and audit writing; do not add tables or change the schema.

## Prerequisites

- Existing `shared`, `usermanagement`, `audit` and `reference` services.
- `donor` remains owned by development's `projects`; the `/donors` reporting adapter calls its public service.
- Grant calendar entries and grant-report submission depend on the `wee` module's service for grant report data and mutation.
- Report document metadata and downloads depend on the `documents` module's service.
- WEE applications depend on reporting-owned projects. Build the public project lookup first, then the WEE grant-report service, then complete the reporting calendar.
- The required slices exist in `pillars.wee` and `documents`; use their public services, never their repositories/entities.
- Project base list/detail can ship before participant and WRO services; project nested includes remain deferred until those owner services are available.

## Routes

- `/projects`: list, get with optional `applications`, `awards`, `disbursements`, `reports`, create, patch, and soft-delete.
- `/donors`: list, get with optional `projects`, create, patch, and soft-delete.
- `/reports`: list the combined calendar, return the reports catalog, create a narrative deadline, create report document metadata, submit narrative reports, submit grant reports, and download report documents.

Follow the exact camelCase query keys, payloads and response fields, statuses and permissions in the portal contract. SQL column/table names and logical `table=` values remain unchanged. The report calendar combines `narrative_report` with grant reports, computes `pending`/`overdue`/`submitted`, applies its filters, and orders by due date. Narrative due date is the period end and its owner is the pillar lead.

## Decided design

- Own `narrative_report`; reuse development's project/donor persistence and public snapshots; no schema change.
- `/donors` is an adapter over `platform.projects.service.DonorService`.
- Use `wee` and `documents` public services for their owned data, once available.
- Every reporting route follows the same global HTTP CRUD gates as the rest of the backend. Pillar
  ids and filters are domain inputs only; they do not scope visibility or permission checks.
- Refuse project deletion when grant applications exist and donor deletion while projects reference it.
- Audit each successful write exactly once in the transaction, including document downloads as required by the contract.
- Do not add a backend CSV export route; the platform decision to omit backend CSV overrides the portal contract's older `/reports` CSV entry.
- A grant-report calendar owner is the lead user of its project's pillar (`project.pillar_id → pillar.lead_user_id`); resolve the display name through the usermanagement service. No new owner column is needed.
- READ exposes both narrative and grant calendar rows and the read-only catalog globally. Grant titles are generated from the period-end quarter.

## Done when

- Project and donor routes enforce the contract's validation, uniqueness, global CRUD gates and deletion rules.
- Project base list/detail and writes are available; nested project includes are deferred until participant/WRO display services exist.
- Narrative report creation, listing and submission work; the report calendar and catalog match the contract once their `wee` and `documents` dependencies are available.
- Document links/downloads use the documents service and its audit behavior; no direct access to another module's repository or entity.
- Every successful write is audited once, pagination follows shared filters, and tests cover global CRUD permissions, explicit pillar filters, derived calendar statuses, and deletion guards.
- `./gradlew build` and the relevant tests pass. Any unimplemented prerequisite integration is reported explicitly.

## What to raise

- File storage remains metadata-only in the portal contract; use the existing documents contract and do not invent an upload or signed-URL mechanism here.

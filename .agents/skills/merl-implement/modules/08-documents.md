# Module brief 08: `documents` (document metadata, requirement checks and audited downloads)

**Package ownership.** `platform.documents`.

Plan: *Modules → 8. `documents`* (tier 2, foundation). Contracts: mobile *Documents* and
*Enrolments* (`documents` status list); portal *Field submissions*, *Pillar records*, *Grants*,
*Organisation assessments*, *Reports* (each `?table=document` call) and the *File storage* open
question. Schema: `document`, `document_requirement`.

## Goal

One document service that every record module calls, from both channels. It records what was
captured (metadata only, until file storage is decided), checks a form's documents against
`document_requirement`, lists a record's documents, reports an enrolment's document status, and
audits each download as `DOWNLOAD`.

## Prerequisites

- What exists: `DocumentRequirement` (entity, repository, mapper) and
  `DocumentRequirementService.listRequirements()`, which `/references` uses.
- `@Auditable` and the audit write path. All document endpoints use global HTTP CRUD gates; there
  are no document-specific permission codes or pillar-scoped grants.

No schema change is needed.

## No routes in this module

Every document route in the contracts hangs off another module's resource: `/participants`,
`/field-submissions`, `/pillars/:pillar`, `/assessments`, `/reports`, `/grants`, and the field
app's `documents[]` on each create. Those modules aren't built yet, so `documents` ships the
service they will call, with no controller. Each owner adds its route when it is built.

## Decided design

- **`DocumentCaptureService` and `DocumentQueryService`**, the services the owners call (creating documents; lists, downloads and required status). A document has no pillar of its own, so the
  owner, which knows the record, passes its pillar.
  - `attachFieldDocuments(owner, formCode, pillarId, entries)`: the field app's `documents[]`.
    Each entry becomes one row: `verification_status = PENDING_UPLOAD`, `file_url = NULL`,
    `page_count`, `is_deferred`, `captured_by` = the signed-in user. Only types the form's
    requirements list are accepted. A required type with no entry → 422, and an entry can be
    deferred only when its requirement has `can_defer`.
  - `addDocument(owner, pillarId, documentType, fileUrl)`: the portal's upload metadata, protected
    by global `WRITE`; the row is `UPLOADED` with the given `file_url`.
  - `listDocuments(owner)`: a record's documents, for `include=documents` (the owner checks that the
    caller may see the record).
  - `findDocument(documentId)`, then `downloadDocument(documentId, pillarId)`: the owner resolves
    domain ownership, global `READ` applies, the response includes `file_url`, and one `DOWNLOAD`
    audit row is written.
  - `listEnrolmentDocumentStatus(pillarId, participantId)`: the `ENROLMENT` and the pillar's form
    requirements joined with the participant's documents: `MISSING` (no row, `PENDING_UPLOAD` or
    `REJECTED`), `UPLOADED` or `VERIFIED`.
- **The owner** is a small value (`DocumentOwner`: owner type, owner id, participant id), so
  `participant_id` is always set when there is a participant, which is the plan's key rule: deleting
  the participant cascades to the documents.
- **Enums** (values held only in Java, columns stay `VARCHAR`):
  - `DocumentOwnerType`: the owner types the contracts and seed use (`PARTICIPANT`,
    `PARTICIPANT_STAGE_EVENT`, `LEGAL_CASE`, `MEDIATION_CASE`, `GRANT_APPLICATION`, `GRADUATION`,
    `ACTIVITY_SESSION`, `ACTIVITY_ATTENDANCE`, `ORGANISATION_ASSESSMENT`, `NARRATIVE_REPORT`,
    `GRANT_REPORT`), stored and sent as these names; the seed's lower-case values were upper-cased
    (`docs/sql/2026-11-02-normalise-enum-case.sql`). More are added as owners need them.
  - `VerificationStatus`: `PENDING_UPLOAD`, `UPLOADED`, `VERIFIED`, `REJECTED`.
  - `document_type` stays text: types come from `document_requirement` and the `DOCUMENT_TYPE`
    config list, and are UPPER_SNAKE codes stored and sent as they are (a lower-case one → 422).
- **Audit.** Rows are audited by the entity listener. A download isn't a change, so `AuditWriter`
  gains a method that writes an access row (`DOWNLOAD`) with the document's id and no states.

## Done when

- Field entries become `PENDING_UPLOAD` rows with the owner, participant, pages, deferral and
  capturer; an unlisted type, a missing required type, or a deferral the requirement doesn't allow
  → 422, and nothing is written.
- Portal metadata uses global `WRITE` and is `UPLOADED` with its `file_url`.
- A download uses global `READ` and writes exactly one `DOWNLOAD` row.
- The enrolment status list maps each requirement to `MISSING`, `UPLOADED` or `VERIFIED`, with
  `REJECTED` as `MISSING`.
- `ModuleBoundariesTest` stays green.

## Decisions (2026-10-27, approved)

1. **Documents are a sub-resource of their record** in every owner's routes, with no table name:
   `GET /assessments/:id/documents`, `POST /assessments/:id/documents` (`{ document_type,
   file_url }`), `GET /reports/:id/documents/:docId/download`, and so on. They replace the
   contracts' `?table=document` calls, as each owner is built. The field app keeps `documents[]` on
   each create.

## Raise these; don't decide them alone

1. **File storage.** The contracts leave it open: clients send a `file_url`, and the mock marks
   download URLs `simulated: true`. Until it is decided, a download returns the stored `file_url`.
2. **Verification.** The mobile contract says portal staff set `VERIFIED` or `REJECTED`, but no
   contract has a route for it, so it isn't built.

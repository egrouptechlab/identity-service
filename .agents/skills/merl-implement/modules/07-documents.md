# Document integration for module 16

**Package ownership.** `platform.documents`.

Retain development's `documents` module, enum/schema mappings, field capture,
requirement validation and enrolment-status services. Reporting calls public document
services, never document entities or repositories.

- `ReportDocumentCaptureService` creates metadata for logical `narrative_report` and
  `grant_report` owners; database enums stay in development's existing representation.
- `DocumentQueryService` validates exact report/document ownership and uploaded/verified
  state before submission. Ordinary metadata excludes the file URL; downloads record
  one `DOWNLOAD` audit entry before returning it.
- Global HTTP CRUD grants apply to report and non-report document routes alike; pillar ids
  remain ownership/workflow data and do not scope authorization.
- `DocumentReviewService` verifies/rejects uploaded rows through the normal `UPDATE` gate and
  stores the reviewer and timestamp. It adds no standalone route.
- V3 is retained solely as an idempotent DOCUMENT_VERIFY catalog insert. Apply it manually
  as documented in `docs/backend-module-implementation.md`; schema changes remain hand-run SQL only.
- No storage provider, signed URL mechanism, new table or Redis key.

Tests retain development's `DocumentServicesTest` and add `ReportingDocumentServicesTest`.
Database audit-listener/transaction behavior still requires deployment integration checks.

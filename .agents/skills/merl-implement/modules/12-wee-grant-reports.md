# Module 12 slice: WEE grant reports for reporting

WEE owns this slice and its supporting application/award/disbursement models under the
direct role packages of `pillars.wee`, within the pillar-owned WEE boundary.
This does not implement the complete application, award, payment or field workflow.

- Create deadlines through `POST /grants?table=grant_report`; submit through
  `PATCH /reports/:id?table=grant_report`.
- Only approved awards can receive reports; reporting dates must be ordered.
- Submissions require an uploaded/verified document owned by the exact logical grant report.
- `platform.projects.service.ProjectService` supplies project/pillar snapshots. Documents are validated
  through `platform.documents.service.DocumentQueryService`; neither owner exposes repositories/entities.
- Global HTTP method grants apply to grant reports like every other resource: reads need `READ`,
  creates need `WRITE`, and updates need `UPDATE`. Pillar ids remain workflow/domain data only.
- Calendar snapshots, reportable-award catalog data and project metrics remain WEE-owned.
  Cross-pillar `reporting` composes their public DTOs; there is no WEE-to-reporting dependency cycle.
- Use `platform.audit.write` for entity writes in the owning transaction. No new schema or role grants.

Tests: `pillars.wee.service.GrantReportServiceTest`, `pillars.wee.controller.GrantReportControllerTest`, reporting
calendar/catalog/route tests, and `ModuleBoundariesTest`. Native SQL and JPQL execution,
database auditing and rollback remain unverified by the Mockito-only suite.

# Donor integration for module 16

**Package ownership.** `platform.reference` aggregates references; donor persistence remains in `platform.projects`.

Development's `projects` module remains the persistence owner for donors and projects.
`platform.projects.service.DonorService` supplies reference dropdowns and donor CRUD; the
`reporting` adapter adds donor detail, optional projects and derived totals without using
another module's entities or repositories.

- Existing donor list/create/PATCH contracts and lookup rules remain available.
- CamelCase metadata aliases are accepted without removing legacy snake_case inputs/outputs.
- Global HTTP method grants govern donor routes: `READ`, `WRITE` and `UPDATE`; soft deletion
  additionally requires `DELETE`. Donors follow the same model as every other backend resource.
- The owning service refuses deletion while undeleted projects reference a donor.
- Case-insensitive uniqueness, optional-text clearing, status changes and soft deletion
  retain development's behavior. Audit writes use `platform.audit.write` once per changed entity.
- No new tables or role assignments.

Tests: `platform.projects.service.DonorServiceTest`,
`platform.projects.controller.DonorControllerTest` and `reporting.ReportRoutesTest`.

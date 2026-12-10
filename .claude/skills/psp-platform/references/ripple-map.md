# Ripple map: what an onboarding backend change affects

Every spec and every review fills in the **Ripple** table: one row per item below, each marked
*affected* (with what must change) or *not affected* (with why).

## Outside this repo

| Dependency | What breaks it / what it needs | Rule |
|---|---|---|
| **Portal frontend** (separate repo) | A field, status value, error code or route shape changes | Check the portal integration and update the Postman collection and relevant docs in the same change. |
| **Collection service** | Uses identity's signed grants; owns collection setup and its dashboard routes | Check its audience and signed-claims verifier before changing identity's grant contract |
| **Payout service** | Uses identity's signed grants; owns payout setup and its dashboard routes | Check its audience and signed-claims verifier before changing identity's grant contract |
| **SQL Server identity database** | A route needs a new column or table | Update the idempotent manual `database/identity_mssql_patch.sql`; Flyway is disabled |

## Artefacts in this repo

| Artefact | Changes when |
|---|---|
| `docs/customer-registration.md`, `docs/onboarding-delivery-status.md`, `docs/process-flows.md` | A customer/auth route, flow or integration status changes |
| `database/identity_mssql_patch.sql` | A schema change is needed; the patch must remain safe to rerun |
| `.claude/skills/psp-platform/references/schema.md`, `onboarding-checklist.md` | The schema or a business rule changed |
| `postman/stride-identity-service.postman_collection.json` | A route's request/response shape changes |
| `README.md`, `docker/stack.*.env`, `src/main/resources/application*.yml` | A new environment variable, or a renamed database or app name |
| `.github/workflows/ci.yml` | A new test command, a new required check |
| `ArchitectureTest` | A new module needs a dependency-rule change |

## Release order for a change the frontend depends on

1. This service ships the route (or the changed shape) on `development`, deployed to the dev
   environment.
2. The portal frontend points its `PORTAL_API_LIVE_ROUTES` (or equivalent) at it and verifies.
3. Production: this service deploys first, then the frontend.

Removing a field the frontend reads happens only after the frontend stopped reading it, in a later
change — the same ordering discipline as adding one, reversed.

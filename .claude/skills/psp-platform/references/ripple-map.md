# Ripple map: what an onboarding backend change affects

Every spec and every review fills in the **Ripple** table: one row per item below, each marked
*affected* (with what must change) or *not affected* (with why).

## Outside this repo

| Dependency | What breaks it / what it needs | Rule |
|---|---|---|
| **Portal frontend** (separate repo) | A field, status value, error code or route shape this service returns differently from the spec's JSON examples | The spec's examples are the contract; a deviation is a breaking change to a repo this one can't see. Raise it and update the spec in the same change, never ship a silent rename |
| **Collection service** | ONB-06/07 (feature sync, collection setup) assumes a `GET .../collection` call or an outbox event reaches it. **Also now depends on this service to authenticate its own callers** (decided 2026-11-18: this is Central Authentication) | If a design needs a new field or behaviour from that service, it's an open question for that team, not something to stub locally. A change to the auth/token contract is a breaking change to a service this one can't see — raise it first |
| **Payout service** | ONB-06/08 (feature sync, payout setup) likewise. **Also now depends on this service for authentication**, same as collection | Same — raise, don't stub; same caution on the auth contract |
| **identity.sql itself** | A route needs a column or table that doesn't exist (`references/schema.md` → Open questions) | Write the Flyway migration script and get it confirmed before coding against the missing column; never invent a workaround table |

## Artefacts in this repo

| Artefact | Changes when |
|---|---|
| `docs/Merchant Onboarding API — Backend Spec.md` | A route, payload, status code or error code changes from what's written — update the spec in the same change, it's the contract the frontend codes against |
| `docs/sql/identity.sql` | Never edited directly for a schema change — see migrations below |
| `src/main/resources/db/migration/` | A new column/table a design needs (numbered after `V3__document_verify_permission.sql`) |
| `.claude/skills/psp-platform/references/schema.md`, `onboarding-checklist.md` | The schema or a business rule changed |
| `docs/api-testing/postman/` | A route's request/response shape changed (if/when a collection is restored here) |
| `README.md`, `docker/stack.*.env`, `src/main/resources/application*.yml` | A new environment variable, a renamed database/app name (the migration off `creaw_merl_platform`/`creaw-merl-backend-service` is itself ripple from brief `00-foundation`) |
| `.github/workflows/ci.yml` | A new test command, a new required check |
| `ModuleBoundariesTest` (or its successor for the new package) | A new module needs a tier entry, or the rule set changes |

## Release order for a change the frontend depends on

1. This service ships the route (or the changed shape) on `development`, deployed to the dev
   environment.
2. The portal frontend points its `PORTAL_API_LIVE_ROUTES` (or equivalent) at it and verifies.
3. Production: this service deploys first, then the frontend.

Removing a field the frontend reads happens only after the frontend stopped reading it, in a later
change — the same ordering discipline as adding one, reversed.

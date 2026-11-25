# Ripple map: who a backend change affects

The backend has three clients it doesn't control, plus artefacts in this repo that must move with the
code. Every spec and every review fills in the **Ripple** table: one row per item below, each marked
*affected* (with what must change) or *not affected* (with why).

## Dependent services

| Client | Talks to | What breaks it | Rules |
|---|---|---|---|
| **Portal** (Next.js back office; repo `egrouptechlab/creaw-admin-dashboard`) | Portal routes in `docs/portal-api-contract.md`; mixed `snake_case` (admin, record tables) and camelCase | Renamed or removed fields, changed casing, changed status or `errorCode`, changed list filters or pagination, a new required field | Additive changes are safe. Anything else needs the portal team told and a release plan. The personal skill `merl-portal-nextjs-implementation` covers the portal side |
| **Field app** (Android, offline; repo `egrouptechlab/creaw-field-app`) | `/field/*` and `/field/sync` in `docs/mobile-api-contract.md`; camelCase | Any non-additive change. **Old app versions stay in the field for weeks** and replay queued offline items later; there is no version gate yet (`426 APP_UPGRADE_REQUIRED` is reserved, not built) | Additive only, and new fields optional. Keep accepting what older apps send. Replays must stay idempotent on `clientId`. A form-to-table mapping change updates the mobile contract's mapping tables |
| **Channels service** (USSD now, WhatsApp later; repo `egrouptechlab/creaw-survivor-self-service`) | `/api/v1/channel/*` in `docs/participant-feedback-design.md` §3; private network; service account | A changed channel API shape, a caller-token or context change, VAWG data reaching the context, changed answer codes | Additive and versioned under `/api/v1/channel`. **The backend ships first**, then the channels service. Labels sent to it must be neutral |

## Artefacts in this repo

| Artefact | Changes when |
|---|---|
| `docs/portal-api-contract.md` / `docs/mobile-api-contract.md` | Any route, payload, status code, rule or list-code change |
| `docs/api-testing/postman/creaw-merl.postman_collection.json` | Any new or changed route (every route has a request) |
| `docs/creaw.sql` + `docs/sql/YYYY-MM-DD-*.sql` | Any column, table, index, seed, permission code or enum value stored in rows |
| `docs/auth-and-permissions.md` | A new permission code or a change to which roles hold one |
| `RoutePermissionManager` | Any new route |
| `shared.redis.RedisKeys` | A new Redis key |
| `application.yml` (`merl.*`) / README env table | A new setting or environment variable |
| `docs/backend-modules-plan.md` / `docs/architecture.md` | A new module, owner, tier or cross-cutting rule |
| Reporting and dashboards (`reporting`, `*MetricsService`) | A change to what a count includes (statuses, soft deletes, pillars) |
| `/references` lists (`platform.reference`, `merl.reference.lists.*`) | A new list code or value the clients render |

## Deploy order for a cross-service change

1. Schema script run on the target database (hand-run; Hibernate refuses to start on a mismatch).
2. Backend deployed (`development` → dev automatically; `main` → prod by the deploy workflow).
3. Then clients that use the new shape: portal, field app release, channels service.

Removing an old field happens only after every client stopped sending or reading it, in a later change.

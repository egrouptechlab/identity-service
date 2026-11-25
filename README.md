# Stride Identity Service

The backend for merchant onboarding: sign-in, KYB, documents and checks, features, and collection/
payout setup, consumed by the PSP back-office portal. The contract is
[`docs/Merchant Onboarding API — Backend Spec.md`](<docs/Merchant Onboarding API — Backend Spec.md>);
the schema is [`docs/sql/identity.sql`](docs/sql/identity.sql).

This repository is being migrated from the CREAW MERL backend to the onboarding backend
(module brief `00-foundation`): the code under `com.egroup.creawmerl` below is the old MERL
service, still present until that migration's removal step runs, not the onboarding backend's
design.

## Tech stack

- Java 25, Spring Boot 3.5 (Web, Security, Validation, Data JPA, Data Redis, AOP, Actuator)
- SQL Server (`identity`), Redis
- Gradle (Kotlin DSL) with the wrapper, Lombok

## Package architecture (legacy MERL code, pending removal)

Under `com.egroup.creawmerl`:

```text
shared                         Module-independent DTOs, errors, row state, Redis and utilities
platform
  auth, usermanagement         Identity and scoped permission checks
  security                    Authentication filter/session context and security configuration
  audit                       Audit read API and independent write/ infrastructure
  reference, pillar, location  Reference aggregation and independently owned metadata
  documents, pipeline, projects, people
  participants, enrolment, referrals, programmes
  feedback                     Participant feedback from the channels and its portal queue
  feedback                     Participant feedback from the channels and its portal queue
pillars
  vawg                        VAWG services and records
  wee
    grants                    Application/award/disbursement models and business-sector enum
    reporting                 WEE grant-report persistence, services and metrics
  wros                        Women's Rights Organisations records
reporting                     Cross-pillar reports, pillar summaries and portal reporting adapters
channels
  notification                NotificationService with local/unconfigured adapters
```

Controllers, including `/field` endpoints, stay with their owning modules. `platform.pillar` owns pillar metadata;
`platform.reference` only aggregates public service DTOs. `shared` imports no module code.
Code review enforces logical-module cycles, tiers and repository/entity isolation (no test does),
including boundaries between modules inside `platform`.
The audit write boundary can depend only on shared utilities and the security context, never the
audit read API or user management, so auditing users does not create a module cycle.

## Configuration

Pick the profile with `SPRING_PROFILES_ACTIVE` (`local` when unset).

| Profile | Where its settings come from |
|---|---|
| `local` | `application-local.yml` and `application-local-base.yml` in this repo |
| `dev`, `prod` | Config Server (`stride-config-repo`); see *Central configuration* below |

**No credential is ever committed to this repository.** The committed config files hold only
`${VARIABLE}` references and safe local defaults; real values come from your environment locally,
and from Portainer's stack variables and Config Server in dev and prod. `docker/stack.example.env`
lists every variable a stack sets; `docker/*.env` and `.env` files are gitignored.

`local` connects to the local SQL Server `identity` database and a local Redis. Set
`LOCAL_DB_PASSWORD` in your environment; `LOCAL_DB_URL` and `LOCAL_DB_USER` default to localhost
and `sa`, and Redis defaults to `localhost:6379`. `/identity/auth/validate` also needs
`SIGNED_GRANTS_PRIVATE_KEY` (a PKCS#8 RSA key; generate a throwaway one locally).

```bash
export LOCAL_DB_PASSWORD='<local SQL Server password>'
./gradlew bootRun
```

The schema is managed manually. The existing SQL Server `identity` database is loaded from the
converted identity schema. Apply [`database/identity_mssql_patch.sql`](database/identity_mssql_patch.sql)
once to bring it up to the columns and reference rows required by this service; the script is safe
to rerun. Flyway and Hibernate schema migration are disabled. The imported schema uses
`decimal(20,0)` for MySQL unsigned IDs, so Hibernate's `Long` type validator cannot validate it.
The old MySQL scripts
under `src/main/resources/db/migration` are retained only as historical source material.

The legacy MERL role catalogue and auth rules (`merl.auth.*`) are still in `application.yml` and
still enforced by the code under `com.egroup.creawmerl`; they are retired along with that code,
not carried into the onboarding backend's own permission model
([`.claude/skills/psp-platform/references/api-conventions.md`](.claude/skills/psp-platform/references/api-conventions.md)).

### Signed peer grants

`POST /identity/auth/validate?audience=psp.collection` (or `psp.payout`) returns
`X-User-Grants-Signed`, an RS256 JWT valid for 60 seconds. The reverse proxy must select the
audience for the destination service and overwrite every incoming `X-User-*` header. Set
`SIGNED_GRANTS_PRIVATE_KEY` to a base64-encoded PKCS#8 RSA private key of at least 2048 bits;
without it, validation fails closed. Configure each peer's existing `SIGNED_CLAIMS_PUBLIC_KEY`
with the matching base64-encoded X.509 public key and enable its
`app.auth.headers.require-signed-grants` setting after the proxy forwards the signed header.
Private keys stay outside the repository. The peer services are not modified by this change.

## Run locally

```bash
./gradlew bootRun
```

The API is served under `/api/v1` on port 8080. The actuator has its own port, 8081, which the stacks don't publish, and has no `/api/v1` prefix:

| Route on port 8081 | Token | Result |
|---|---|---|
| `/actuator/health` | no | `{"status":"UP"}`, or 503 when any component is down |
| `/actuator/health/liveness` | no | the app is running; ignores the database and Redis |
| `/actuator/health/readiness` | no | the app can serve requests: 503 when the database or Redis is down |
| `/actuator/info` | no | empty for now: `{}` |
| `/actuator/prometheus` | no | metrics, for the scraper |
| `/actuator/metrics`, `/actuator/health/{component}` | yes | 401 without one |

The Docker health check calls the readiness route. On the `local` profile, `/actuator/health` also shows component details.

## Tests

```bash
./gradlew test
```

The tests use Mockito, with no database or Redis: services are tested against mocked repositories
and `RedisUtil`; `RoutePermissionManagerTest` checks the code each route needs, and `SharedWebTest` the
error envelope. There are no controller binding or architecture tests. JPQL queries, the metrics repositories' SQL,
the audit entity listener under Hibernate and transaction rollback are therefore not exercised; run
against the real database and Redis for those.

## Docker

```bash
./gradlew bootJar
docker build -f docker/Dockerfile -t stride-identity-service .
```

The default `bootJar` starts `StrideIdentityApplication`. The legacy MERL runtime can be built
separately with `./gradlew legacyMerlBootJar` while its code is retired.

`docker/docker-compose.yml` serves both stacks. Portainer deploys it from Git, and every value comes
from the stack's environment variables in Portainer (Stacks → the stack → Environment variables),
never from a file in the repo: `docker/*.env` is meant to be gitignored (`docker/stack.dev.env` and
`docker/stack.prod.env` were found tracked in git history despite that rule — see the module brief's
part 1 notes), and `docker/stack.example.env` lists the variables. A required variable that is
missing stops the deploy with its name. The app listens on 8080 inside the container; `PORT` is the
host port mapped to it. The actuator listens on 8081, which isn't published.

| Stack | `ENV` | `PORT` | Profile | Image tag |
|---|---|---|---|---|
| development | `dev` | `8194` | `dev` | `stride-identity-service-dev` |
| production | `prod` | `8195` | `prod` | `stride-identity-service-prod` |

Locally: copy `docker/stack.example.env` to `docker/stack.dev.env`, fill it in, and run
`docker compose --env-file docker/stack.dev.env -f docker/docker-compose.yml up` (port 8194).

## Deploying and rolling back

A push to `development` deploys to dev automatically. A push to `main` deploys nothing: prod changes
only when someone runs Actions → **Deploy** → **Run workflow**, which also rolls back by deploying an
earlier commit.


## Central configuration (dev and prod)

The service bootstraps from `src/main/resources/application.yml`. With
`SPRING_PROFILES_ACTIVE=dev` or `prod`, it requires `CONFIG_SERVER_URL`,
`CONFIG_SERVER_USER`, and `CONFIG_SERVER_PASSWORD` and loads
`stride-identity-service/application.yml` plus `application-<profile>.yml` from
`stride-config-repo`. The client fails startup if Config Server is unavailable.

The `local` profile does not contact Config Server. Its `application-local.yml`
remains in this service. Set local database and broker credentials with the
`LOCAL_*` variables documented in that file. Database migrations remain disabled.
Shared defaults needed by local runs are in `application-local-base.yml`; this file is imported only by the local profile.

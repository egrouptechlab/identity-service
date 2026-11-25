# Stride Identity Service

The backend for merchant onboarding: sign-in, merchant capture, KYB documents/checks and decision,
merchant users, and API-client credentials for Collection and Payout — consumed by the PSP
back-office portal. The contract is
[`docs/Merchant Onboarding API — Backend Spec.md`](<docs/Merchant Onboarding API — Backend Spec.md>);
the schema cheat sheet is
[`.claude/skills/psp-platform/references/schema.md`](.claude/skills/psp-platform/references/schema.md),
applied with [`database/identity_mssql_patch.sql`](database/identity_mssql_patch.sql) (see
*Schema* below).

It is also the platform's Central Authentication service: every user and API client signs in
here, and Collection and Payout trust the signed grants it issues.

Feature enablement/suspension and the Collection/Payout setup screens are owned by those services'
own dashboards, not this one — see `docs/onboarding-delivery-status.md` for what's in and out of
scope. For how a request actually moves end to end — login, token rotation, signed peer grants,
the KYB maker/checker decision, audit logging, and more, each with a diagram — see
[`docs/process-flows.md`](docs/process-flows.md).

## Tech stack

- Java 25, Spring Boot 3.5 (Web, Security, Validation, Data JPA, Data Redis, AOP, Actuator)
- SQL Server (`identity`), Redis
- Spring Cloud Config Client (dev/prod settings), Micrometer + Prometheus (metrics)
- Gradle (Kotlin DSL) with the wrapper, Lombok
- JUnit 5, Mockito, AssertJ, ArchUnit (`ArchitectureTest` enforces the package dependency rule)

## Package architecture

Everything is under `com.stride.identity`:

```text
auth        Authentication only: sign-in, sessions, lockout, password change, introspection,
            signed grants
merchant    The onboarding features: capture, profile, list/board, KYB documents, checks and
            decision, merchant users, API clients
platform    Business capabilities several modules use, one small package each:
  person, organisation, account, accesscontrol, reference, audit, notification, security
shared      Technical plumbing only: web envelope, generic exceptions, Redis, util, validation
```

Feature modules (`auth`, `merchant`) are layered (`controller`, `dto`, `mapper`, `model`,
`repository`, `service`, ...). The dependency rule is one-way and enforced by `ArchitectureTest`:
`auth` and `merchant` use `platform` and `shared` but never each other; `platform` never uses a
feature module; `shared` uses nothing. When a feature needs something another feature owns, an
interface in `platform` bridges them (for example `platform/account/AccountSessionControl`, which
`auth` implements). See [`.claude/skills/psp-platform/references/architecture.md`](.claude/skills/psp-platform/references/architecture.md)
for where a new class goes and the naming rules.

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

### Schema

The schema is managed manually, not by Flyway or Hibernate. The existing SQL Server `identity`
database is loaded from the converted identity schema. Apply
[`database/identity_mssql_patch.sql`](database/identity_mssql_patch.sql) once to bring it up to
the columns and reference rows required by this service; the script is safe to rerun. The imported
schema uses `decimal(20,0)` for MySQL unsigned IDs, so Hibernate's `Long` type validator cannot
validate it — schema checks run through the manual patch and integration checks instead. The old
MySQL migration scripts under `src/main/resources/db/migration` are retained only as historical
source material; Flyway itself is disabled (`spring.flyway.enabled: false`) and isn't even a
build dependency.

### Signed peer grants

`POST /identity/auth/validate?audience=psp.collection` (or `psp.payout`) returns
`X-User-Grants-Signed`, an RS256 JWT valid for 60 seconds. The reverse proxy must select the
audience for the destination service and overwrite every incoming `X-User-*` header. Set
`SIGNED_GRANTS_PRIVATE_KEY` to a PKCS#8 PEM-encoded RSA private key of at least 2048 bits (real
newlines or literal `\n` both work); without it, validation fails closed with 503. Configure each
peer's existing `SIGNED_CLAIMS_PUBLIC_KEY` with the matching base64-encoded X.509 public key and
enable its `app.auth.headers.require-signed-grants` setting after the proxy forwards the signed
header. Private keys stay outside the repository. The peer services are not modified by this
change.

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

## Testing the API

A Postman collection covering every route — `/identity/auth/**` and `/merchants/**` (ONB-01
through 05, 09 and 10) plus the three health routes above — lives at
[`postman/stride-identity-service.postman_collection.json`](postman/stride-identity-service.postman_collection.json).
Import it, set the `username`/`password` collection variables to a seeded account, and run
**Auth → Login** first: its test script stores `access_token`/`refresh_token` automatically, and
every other request inherits the collection's bearer auth. Requests that create a merchant,
person, document, merchant user or API client store the resulting id (`merchant_id`, `link_id`,
`document_id`, `client_id`) the same way, so the rest of the flow can be run top to bottom without
copying ids by hand. ONB-06, 07 and 08 have no routes here (see the scope note above) and so no
requests in the collection.

## Tests

```bash
./gradlew test
```

The tests use Mockito, with no database or Redis: services are tested against mocked repositories
and `RedisUtil`, `SharedWebTest` checks the error envelope, and `ArchitectureTest` the dependency
rule. JPQL queries, the SQL Server schema and transaction rollback are not exercised; run the app
against a real database and Redis for those, or exercise it through the Postman collection above.

## Docker

```bash
./gradlew bootJar
docker build -f docker/Dockerfile -t stride-identity-service .
```

The jar starts `StrideIdentityApplication`.

`docker/docker-compose.yml` serves both stacks. Portainer deploys it from Git, and every value comes
from the stack's environment variables in Portainer (Stacks → the stack → Environment variables),
never from a file in the repo: `docker/*.env` is gitignored, and `docker/stack.example.env` lists
the variables. A required variable that is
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

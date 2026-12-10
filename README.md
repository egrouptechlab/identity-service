# Stride Identity Service

The backend for shared customer registration and merchant onboarding: sign-in, merchant capture,
KYB documents/checks and decision, merchant users, and API-client credentials for Collection and
Payout. The current customer and communication contract is
[`docs/customer-registration.md`](docs/customer-registration.md); onboarding delivery status is
[`docs/onboarding-delivery-status.md`](docs/onboarding-delivery-status.md). The schema cheat sheet is
[`.claude/skills/psp-platform/references/schema.md`](.claude/skills/psp-platform/references/schema.md),
applied with [`database/identity_mssql_patch.sql`](database/identity_mssql_patch.sql) (see
*Schema* below).

It is also the platform's Central Authentication service: every user and API client signs in
here, and Collection and Payout trust the signed grants it issues.

Customers can create a pending shared identity account through `POST /identity/customers/register`
and activate it with `POST /identity/customers/verify`; existing users can sign in and call
`POST /identity/customers/enroll` on the same account. New merchant users complete a one-time
invitation through `POST /identity/auth/complete-invitation`. Identity records email requests in
a transactional outbox and publishes `communication.requested` to Communication Service through
RabbitMQ. See [`docs/customer-registration.md`](docs/customer-registration.md) for the contract.

Merchant API clients exchange their client ID and secret at `POST /identity/auth/client-token`.
This returns a bearer access token without a refresh token. The gateway uses that bearer token
with `/identity/auth/validate?audience=psp.collection` or `psp.payout` to obtain current,
merchant-scoped signed grants. Client rotation, suspension and revocation end existing tokens.
`POST /identity/auth/client-logout` ends the current client token or all tokens for that client.
Each deployment accepts clients for one environment: `STRIDE_AUTH_CLIENT_ENVIRONMENT` is
`SANDBOX` in the dev stack and `LIVE` in production. The API gateway owns and enforces IP
allowlists; identity does not store them.

Feature enablement/suspension and the Collection/Payout setup screens are owned by those services'
own dashboards, not this one — see `docs/onboarding-delivery-status.md` for what's in and out of
scope. For how a request actually moves end to end — login, token rotation, signed peer grants,
the KYB maker/checker decision, audit logging, and more, each with a diagram — see
[`docs/process-flows.md`](docs/process-flows.md).

## Tech stack

- Java 25, Spring Boot 3.5 (Web, Security, Validation, Data JPA, Data Redis, AMQP, AOP, Actuator)
- SQL Server (`identity`), Redis, RabbitMQ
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

## Code conventions

- Keep each service method focused on one user action. Use clear verbs such as `verify`, `resend`,
  `review`, and `approve`; extract a helper when it gives a business rule a useful name.
- Keep controllers thin, business rules in services, and persistence in repositories. Put
  `@Transactional` on the service method that owns the complete write, including audit and outbox
  records. Use JPA `@Version` for rows that can receive concurrent updates.
- Prefer Spring Data derived methods for simple predicates. Use `@Query` when joins, grouping, or
  several alternatives make a derived method harder to understand.
- Write JavaDocs for non-obvious behavior, especially authorization, retry, and transaction rules.
  Comments should explain why a rule exists, not repeat what the next line does.
- Log outcomes with stable identifiers and useful error types. Never log passwords, access tokens,
  verification codes, invitation codes, or communication payloads.
- Add tests for behavior and failure cases. Run `./gradlew build` before handing over a change.

## Configuration

Pick the profile with `SPRING_PROFILES_ACTIVE` (`local` when unset).

| Profile | Where its settings come from |
|---|---|
| `local` | `application-local.yml` and `application-local-base.yml` in this repo |
| `dev`, `prod` | Config Server (`stride-config-repo`); see *Central configuration* below |

**No credential is ever committed to this repository.** The committed config files hold only
`${VARIABLE}` references and safe local defaults; real values come from your environment locally,
and in dev and prod from GitHub Environment secrets (sent to Portainer by the deploy) and Config
Server. `docker/service.yml` lists every variable a stack sets; `docker/stack.*.env` hold only
non-secret values, and `docker/*.secrets.env` and `.env` files are gitignored.

`local` connects to the local SQL Server `identity` database, Redis and RabbitMQ. Set
`LOCAL_DB_PASSWORD` in your environment; `LOCAL_DB_URL` and `LOCAL_DB_USER` default to localhost
and `sa`, Redis defaults to `localhost:6379`, and RabbitMQ defaults to `localhost:5672`.
`/identity/auth/validate` also needs
`SIGNED_GRANTS_PRIVATE_KEY` (a PKCS#8 RSA key; generate a throwaway one locally).

Dev and prod use Collection's TLS RabbitMQ broker and virtual host. The identity stack requires
`RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_VHOST`, `RABBITMQ_USERNAME`, and `RABBITMQ_PASSWORD`
from the deployment environment.

```bash
export LOCAL_DB_PASSWORD='<local SQL Server password>'
./gradlew bootRun
```

### Schema

The schema is managed manually, not by Flyway or Hibernate. The existing SQL Server `identity`
database is loaded from the converted identity schema. Apply
[`database/identity_mssql_patch.sql`](database/identity_mssql_patch.sql) to bring it up to
the columns and reference rows required by this service; the script is safe to rerun and drops
the old `api_client.allowed_ips` column. It also adds JPA version columns to mutable identity
rows; apply it before deploying this code. The imported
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

A Postman collection covering the implemented `/identity/auth/**`,
`/identity/customers/**`, and `/merchants/**` routes plus the three health routes above lives at
[`postman/stride-identity-service.postman_collection.json`](postman/stride-identity-service.postman_collection.json).
Import it, set the `username`/`password` collection variables to a seeded account, and run
**Auth → Login** first for protected requests: its test script stores `access_token`/`refresh_token`
automatically. Registration, verification, resend, client-token, and invitation completion are
public requests; customer enrollment requires a user session. Requests that create a merchant,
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

`docker/docker-compose.yml` serves both stacks. Portainer deploys it from Git; `docker/service.yml`
lists every setting the container gets, with no defaults, so a missing one stops the deploy with its
name. Values come from two places:

- **Non-secret** (hosts, ports, URLs, profile): `docker/stack.dev.env` / `docker/stack.prod.env`,
  committed. CI fails if one sets a credential-looking name or a name `service.yml` doesn't read.
- **Secret** (usernames, passwords, keys): GitHub → Settings → Environments → `development` /
  `production` → Environment secrets, named exactly as in `service.yml`.

The app listens on 8080 inside the container; `PORT` is the host port mapped to it. The actuator
listens on 8081, which isn't published.

| Stack | `ENV` | `PORT` | Profile | Image tag | GitHub Environment |
|---|---|---|---|---|---|
| development | `dev` | `8194` | `dev` | `stride-identity-service-dev` | `development` |
| production | `prod` | `8195` | `prod` | `stride-identity-service-prod` | `production` |

Locally: put the secrets in `docker/dev.secrets.env` (git-ignored), then from `docker/` run
`ENV=dev docker compose --env-file dev.secrets.env up` (port 8194).

## Deploying and rolling back

A push to `development` deploys to dev automatically. A push to `main` deploys nothing: prod changes
only when someone runs Actions → **Deploy** → **Run workflow**, which also rolls back by deploying an
earlier commit.

Deploy points the stage's image tag at that commit's image, then calls Portainer's Git-stack
redeploy with the stack's environment set to that commit's `docker/stack.<stage>.env` plus the
GitHub Environment's secrets (replacing what the stack had), and waits until the new container
reports healthy. Each GitHub Environment also needs the deploy plumbing secrets: `DOCKER_USERNAME`,
`DOCKER_TOKEN`, `PORTAINER_URL_DEVELOPMENT`/`_PRODUCTION` and
`PORTAINER_API_TOKEN_DEVELOPMENT`/`_PRODUCTION`. The Portainer stack must be a Git stack named
`stride-identity-service-<stage>` (or set a `PORTAINER_STACK_NAME` variable).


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

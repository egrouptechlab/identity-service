# Stride Identity Service

The backend for shared customer registration and merchant onboarding: sign-in, merchant capture,
KYB documents/checks and decision, merchant users, and API-client credentials for Collection and
Payout. It also serves back-office user management at `/users` and the role catalogue at
`/roles`. The current customer and communication contract is
[`docs/customer-registration.md`](docs/customer-registration.md); onboarding delivery status is
[`docs/onboarding-delivery-status.md`](docs/onboarding-delivery-status.md). The schema cheat sheet is
[`.claude/skills/psp-platform/references/schema.md`](.claude/skills/psp-platform/references/schema.md),
applied with [`database/identity_mssql_patch.sql`](database/identity_mssql_patch.sql) (see
*Schema* below).

It is also the platform's Central Authentication service: every user and API client signs in
here, and Collection and Payout trust the signed grants it issues.

Customers can create a pending shared identity account through `POST /identity/customers/register`
and activate it with `POST /identity/customers/verify`; existing users can sign in and call
`POST /identity/customers/enroll` on the same account. A new merchant user is active immediately:
`POST /merchants/{id}/users` generates a unique initial password and delivers the username and
password by SMS (if a phone
number is on file) or email, and the account must change it at first sign-in. Identity records
these email/SMS requests in a transactional outbox and publishes `communication.requested` to
Communication Service through RabbitMQ. See
[`docs/customer-registration.md`](docs/customer-registration.md) for the customer contract.

Merchant user role and status edits require the current `updatedAt` returned by the list route.
Apply the manual SQL Server patch before running this version; it adds account/link versions and
staff channel access, and removes the old write-replay table. An existing staff account needs a
global `STAFF_ADMIN` assignment before the new staff administration routes can be used.
Account and API-client changes revoke Redis sessions during the database write; a Redis failure
fails that write. Manual reference delivery returns peer outcomes directly and records its
requester in `audit_log`.

Merchant API clients exchange their client key and secret at `POST /identity/auth/client-token`.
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

- Java 25, Spring Boot 3.5 (Web, Security, Validation, Data JPA, Data Redis, AMQP, Actuator)
- SQL Server (`identity`), Redis, RabbitMQ
- Spring Cloud Config Client (dev/prod settings), Micrometer + Prometheus (metrics)
- Gradle (Kotlin DSL) with the wrapper, Lombok
- JUnit 5, Mockito, AssertJ, ArchUnit (`ArchitectureTest` enforces the package dependency rule)

## Package architecture

Everything is under `com.stride.identity`:

```text
auth        Authentication only: sign-in, sessions, lockout, password change, token validation,
            signed grants
merchant    The onboarding features: capture, profile, list/board, KYB documents, checks and
            decision, merchant users, API clients
user        Back-office users: accounts, roles, channel access, and the role catalogue
audit       The audit log's read routes
reference   Delivery of countries and currencies to Collection, Payout and Finance
platform    Business capabilities several modules use, one small package each:
  person, organisation, account, accesscontrol, reference, audit, notification, paymentservice,
  security
shared      Technical plumbing only: web envelope, generic exceptions, Redis, util, validation
```

The larger feature modules (`auth`, `merchant`, `user`) are layered (`controller`, `dto`, `mapper`,
`model`, `repository`, `service`, ...); `audit` and `reference` are small enough to stay flat. The
dependency rule is one-way and enforced by `ArchitectureTest`: feature modules use `platform` and
`shared` but never each other; `platform` never uses a
feature module; `shared` uses nothing. When a feature needs something another feature owns, an
interface in `platform` bridges them (for example `platform/account/AccountSessionControl`, which
`auth` implements). See [`.claude/skills/psp-platform/references/architecture.md`](.claude/skills/psp-platform/references/architecture.md)
for where a new class goes and the naming rules.

## Code conventions

- Keep each service method focused on one user action. Use clear verbs such as `verify`, `resend`,
  `review`, and `approve`; extract a helper when it gives a business rule a useful name.
- Keep controllers thin, business rules in services, and persistence in repositories. Put
  `@Transactional` on the service method that owns the complete write, including audit and outbox
  records. There is no JPA `@Version`: a one-time transition (KYB decision, email-code redemption) locks
  its row on load (`@Lock(PESSIMISTIC_WRITE)`), and portal edits are checked with `RowVersions`.
- Prefer Spring Data derived methods for simple predicates. Use `@Query` when joins, grouping, or
  several alternatives make a derived method harder to understand.
- Write JavaDocs for non-obvious behavior, especially authorization, retry, and transaction rules.
  Comments should explain why a rule exists, not repeat what the next line does.
- Log outcomes with stable identifiers and useful error types. Never log passwords, access tokens,
  verification codes, or communication payloads.
- Add tests for behavior and failure cases. Run `./gradlew build` before handing over a change.
- Run `git config core.hooksPath .githooks` once per clone. The pre-commit hook then formats Java with
  Spotless and re-stages the committed files; partially staged files are left as staged, with a warning.

## Configuration

Pick the profile with `SPRING_PROFILES_ACTIVE` (`local` when unset).

| Profile | Where its settings come from |
|---|---|
| `local` | `application-local.yml` for connections and local auth; `application-local-base.yml` for shared framework defaults |
| `dev`, `prod` | Config Server (`stride-config-repo`); see *Central configuration* below |

**No credential is ever committed to this repository.** The committed config files hold only
`${VARIABLE}` references and safe local defaults; real values come from your environment locally,
and in dev and prod from GitHub Environment secrets (sent to Portainer by the deploy) and Config
Server. `docker/service.yml` lists every variable a stack sets; `docker/stack.*.env` hold only
non-secret values, and `docker/*.secrets.env` and `.env` files are gitignored.

`local` connects to the SQL Server `identity` database at `localhost:1433`, Redis at
`localhost:6379`, and RabbitMQ at `localhost:5672` using the `/` virtual host. Runtime settings
are listed in `application-local.yml`. Copy `.env.example` to the Git-ignored `.env.local`, fill in
the SQL Server and RabbitMQ passwords, and generate a throwaway PKCS#8 RSA key. Signed grant
validation needs that key. Reference delivery also needs each target's base URL and service token;
leave a target blank until the peer service is available.
For IDE launches from the project root, the local profile also loads the Git-ignored
`.local/application-local-secrets.yml` when present. Put local database and broker credentials
there if the IDE does not inherit `.env.local`.

Dev and prod use Collection's TLS RabbitMQ broker and virtual host. The identity stack requires
`RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_VHOST`, `RABBITMQ_USERNAME`, and `RABBITMQ_PASSWORD`
from the deployment environment.

```bash
cp .env.example .env.local
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out .local-signed-grants-private.pem
# Fill LOCAL_DB_PASSWORD and LOCAL_RABBITMQ_PASSWORD in .env.local.
set -a; source .env.local; set +a
./gradlew bootRun
curl http://localhost:8080/api/v1/actuator/health/readiness
```

Start Redis before running the app. If you use Docker, `redis:7-alpine` on host port 6379 works.
RabbitMQ must have the `local.communication` exchange and a consumer binding before notification
messages can be delivered; the app can start without the consumer.

### Schema

The schema is managed manually, not by Flyway or Hibernate. The existing SQL Server `identity`
database is loaded from the converted identity schema. Apply
[`database/identity_mssql_patch.sql`](database/identity_mssql_patch.sql) to bring it up to
the columns and reference rows required by this service; the script is safe to rerun and drops
the old `api_client.allowed_ips` column. It also adds JPA version columns to mutable identity
rows; apply it before deploying this code. Then run
[`database/identity_common_columns.sql`](database/identity_common_columns.sql), which gives every
business table the `created_at`, `updated_at`, `status` and `status_description` columns that
`BaseEntity` maps: without them this code's queries fail. Then run
[`database/identity_base_entity_alignment.sql`](database/identity_base_entity_alignment.sql) **before**
deploying the build that maps each table's `status` as an enum (`StatusEntity`): it stops, changing
nothing, if any table holds a status its enum doesn't allow (fix those rows first, or a load of them
fails), and gives `audit_log`, `identity_outbox_event` and `customer_profile` the `created_at`/`updated_at`
columns every table now has. Last,
[`database/identity_client_key_rename.sql`](database/identity_client_key_rename.sql) renames
`api_client.client_id` to `client_key`; run it together with the deploy, as older code needs the old name. The imported
schema uses `decimal(20,0)` for MySQL unsigned IDs, so Hibernate's `Long` type validator cannot
validate it — schema checks run through the manual patch and integration checks instead. The old
MySQL migration scripts under `src/main/resources/db/migration` are retained only as historical
source material; Flyway itself is disabled (`spring.flyway.enabled: false`) and isn't even a
build dependency.

`dbo.country` holds the countries Identity offers: a row there requires a configured currency and
phone format and can be offered in merchant capture or delivered to Collection and Payout.

The patch drops tables nothing reads or writes: `consent`, `customer_product` and
`person_address` (left over from the old platform), `user_channel_access` (replaced by
`staff_channel_access`) and `country_catalogue` (a lookup list no code used). It prints each
table's row count before dropping it, so back up any that still hold rows you want to keep.

### Back office current user

The back office reads `GET /api/v1/identity/auth/me` with the user's access token. It returns
the account profile, current global role codes, and permission codes. The dashboard uses these
grants for navigation and action visibility. An account that still must change its initial
password has an empty permission list until `POST /identity/auth/change-password` succeeds.
An administrator can recover another active back-office user through
`POST /api/v1/users/{id}/reset-credentials` with a reason and the account's `updatedAt` value.
Identity ends that account's sessions and emails a new temporary password. The user
must change it when they next sign in.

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
set -a; source .env.local; set +a
./gradlew bootRun
```

The API is served under `/api/v1` on port 8080 locally (`PORT` on the stacks), and so is the actuator, at `/api/v1/actuator`:

| Route under `/api/v1` | Token | Result |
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
**Auth → Login** first for protected requests: its test script stores `accessToken`/`refreshToken`
automatically. A back-office account gets a sign-in code first: set `otp_code` and run **Verify sign-in
code**. Registration, verification, resend, and client-token are public requests; customer
enrollment requires a user session. Requests that create a merchant,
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

The app listens on `PORT`, actuator included, and the stack publishes that same port on the
host.

| Stack | `ENV` | `PORT` | Profile | Image tag | GitHub Environment |
|---|---|---|---|---|---|
| development | `dev` | `8088` | `dev` | `stride-identity-service-dev` | `development` |
| production | `prod` | `8195` | `prod` | `stride-identity-service-prod` | `production` |

Locally: put the secrets in `docker/dev.secrets.env` (git-ignored), then from `docker/` run
`ENV=dev docker compose --env-file dev.secrets.env up` (port 8088).

## Deploying and rolling back

A push to `development` deploys to dev automatically. A push to `main` deploys nothing: prod changes
only when someone runs Actions → **Deploy** → **Run workflow**, which also rolls back by deploying an
earlier commit.

Deploy points the stage's image tag at that commit's image, then calls Portainer's Git-stack
redeploy with the stack's environment set to that commit's `docker/stack.<stage>.env` plus the
GitHub Environment's secrets (replacing what the stack had), and waits until the new container
reports healthy. Each GitHub Environment also needs the deploy plumbing secrets: `DOCKER_USERNAME`,
`DOCKER_TOKEN`, `PORTAINER_URL_DEVELOPMENT`/`_PRODUCTION` and
`PORTAINER_API_TOKEN_DEVELOPMENT`/`_PRODUCTION`. The development Portainer stack must be a Git
stack named `identity-service-development`; the production stack keeps the name
`stride-identity-service-production`. Set `PORTAINER_STACK_NAME` in the matching GitHub Environment
to override either name.


## Central configuration (dev and prod)

The service bootstraps from `src/main/resources/application.yml`. With
`SPRING_PROFILES_ACTIVE=dev` or `prod`, it requires `CONFIG_SERVER_URL`,
`CONFIG_SERVER_USER`, and `CONFIG_SERVER_PASSWORD` and loads
`stride-identity-service/application.yml` plus `application-<profile>.yml` from
`stride-config-repo`. The client fails startup if Config Server is unavailable.

The `local` profile does not contact Config Server. Its `application-local.yml` holds local
database, Redis, RabbitMQ, and sandbox authentication settings. Set credentials with the
`LOCAL_*` variables documented there, and provide `SIGNED_GRANTS_PRIVATE_KEY` when testing signed
grants. `application-local-base.yml` holds shared framework defaults and is imported only by the
local profile. Database migrations remain disabled.

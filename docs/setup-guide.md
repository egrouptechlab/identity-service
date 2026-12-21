# Identity Service: New Environment Readiness Guide

What must be ready before this service is deployed to a new environment. `<env>` is the environment
name, `<profile>` is its Spring profile (`dev` or `prod`), and `<prefix>` is the start of its RabbitMQ
names (`dev` or `prod`).

The service reads its properties from **`stride-config-repo`** through the Config Server. The
container supplies only the hosts and credentials those properties refer to. For more on deploying and
rolling back, see the [README](../README.md#deploying-and-rolling-back).

## Checklist

- [ ] [1. Infrastructure](#1-infrastructure) is running and reachable
- [ ] [2. Database](#2-database) has its schema and base data
- [ ] [3. Config repo](#3-config-repo) has the environment's properties, pushed
- [ ] [4. Environment values and secrets](#4-environment-values-and-secrets) are set
- [ ] [5. RabbitMQ](#5-rabbitmq) user has the right permissions
- [ ] [6. Other services](#6-other-services) are ready, with matching tokens
- [ ] [7. Deployment target](#7-deployment-target) is set up
- [ ] [8. Deploy and verify](#8-deploy-and-verify) passes

---

**Names differ from the other services:** `<env>` is `dev` or `prod` in file, image and container
names, but the GitHub Environments are called `development` and `production`.

**Use the `dev` or `prod` profile.** The merchant check provider exists only for `local`, `dev` and
`prod`, so a new profile name needs a code change first.

**Deploy Identity first.** The other services get their merchants, currencies and countries from it.

---

## 1. Infrastructure

| Needed | Used for | If it is unavailable |
|---|---|---|
| Config Server | All properties | The service does not start |
| RabbitMQ, with TLS | Sending sign-in codes and passwords by SMS and email | The service does not start |
| SQL Server | Accounts, merchants, roles, API clients | Requests fail and readiness is `DOWN` |
| Redis | Sessions | Nobody can sign in, and readiness is `DOWN` |
| Communication service | Delivers those messages | **Users do not receive sign-in codes** |
| Docker host with Portainer | Runs the container | Nothing can be deployed |

| Direction | Allow |
|---|---|
| Out | Config Server, SQL Server, Redis, RabbitMQ, and Collection, Payout and Finance |
| In, from the gateway (Nginx) | Sign-in, customer, merchant and user routes, and token validation |

> **Security:** for each request to Collection, Payout or Finance, the gateway calls
> `/api/v1/identity/auth/validate` and passes on the result. It must overwrite every incoming
> `X-User-*` header.

---

## 2. Database

Nothing creates or updates the schema automatically. Before the first deploy:

1. **Create the database** and a login for the service.
2. **Restore the base schema.** It is not in this repo; get it from the team. The files in
   `src/main/resources/db/migration` are old MySQL scripts: do not run them.
3. **Apply the patch.** It adds missing tables and columns, products, roles, permissions, currencies
   and countries, and is safe to re-run:

   ```bash
   sqlcmd -S <server> -i database/identity_mssql_patch.sql
   ```

   Then add the columns every table shares. It is safe to re-run, and prints any column still missing:

   ```bash
   sqlcmd -S <server> -i database/identity_common_columns.sql
   ```

   Then rename `api_client.client_id` to `client_key`. On an existing environment, run this together
   with the deploy, because older code still reads `client_id`:

   ```bash
   sqlcmd -S <server> -i database/identity_client_key_rename.sql
   ```

4. **Test environments only:** run `database/seed.sql` for test users and merchants. Collection's and
   Payout's development seeds need it.

> **Check the database name first.** The patch, the common columns script and
> the client key rename contain `USE [identity];` and the seed contains
> `USE [identity_dev];`. These override `-d`. Edit the line to match your database, or the script
> changes the wrong one.

> **Back up first on an existing database.** The patch drops old unused tables.

> **Never run `seed.sql` in production.** Every account it creates shares one password that is written
> in the file.

---

## 3. Config repo

In `stride-config-repo`:

| File | Holds | Action |
|---|---|---|
| `application.yml` | Values shared by all services | None |
| `stride-identity-service/application.yml` | Settings that are the same in every environment | None |
| `stride-identity-service/application-<profile>.yml` | Settings specific to the environment | Create it by copying `application-dev.yml`, or review it if it exists |

Check these in the profile file:

| Property | What to check |
|---|---|
| `spring.data.redis.ssl.enabled` | Set from `REDIS_SSL` in `prod`, but **missing in `dev`**, where `REDIS_SSL` has no effect. Add it if Redis needs TLS |
| `merl.auth.fixed-code` | Only in `dev`. No code reads it, so it does not give a fixed sign-in code |

The shared file also has many `merl.*` settings from an older project. This service does not read them.

RabbitMQ and the other services' addresses are **not** in the config repo. They come directly from the
container's variables in section 4.

The Config Server reads from Git, so **push the change** to the branch it uses (`GIT_BRANCH`, default
`main`). Restart the service to pick up later changes.

---

## 4. Environment values and secrets

`docker/service.yml` passes these to the container. All are required unless marked optional; a missing
required value stops the deploy.

### Not secret: `docker/stack.<env>.env`

| Variable | Value |
|---|---|
| `PORT` | Port the service listens on |
| `JAVA_OPTS` | JVM memory, such as `-Xmx512m -Xms256m` |
| `SPRING_PROFILES_ACTIVE` | The profile, which selects the config repo file |
| `CONFIG_SERVER_URL` | Config Server address |
| `API_CLIENT_ENVIRONMENT` | `SANDBOX` or `LIVE`. Only API clients of this type can sign in |
| `DB_URL` | SQL Server JDBC URL, including the database name |
| `REDIS_HOST`, `REDIS_PORT`, `REDIS_SSL` | Redis address, and whether it uses TLS |
| `COMMUNICATION_EXCHANGE` | `<prefix>.communication`, such as `prod.communication` |
| `RABBITMQ_HOST`, `RABBITMQ_PORT` | Broker address. TLS is always on, so use the TLS port (usually `5671`) |
| `COLLECTION_SERVICE_BASE_URL`, `PAYOUT_SERVICE_BASE_URL`, `FINANCE_SERVICE_BASE_URL` | Each service's address, ending in `/api/v1` |

### Secret: GitHub, Settings, Environments, `development` or `production`

Use these exact names. Never put them in a stack file; CI rejects it. Use different secrets in each
environment.

| Secret | Value |
|---|---|
| `CONFIG_SERVER_USER`, `CONFIG_SERVER_PASSWORD` | Config Server login |
| `DB_USERNAME`, `DB_PASSWORD` | Database login |
| `REDIS_PASSWORD` | Redis password |
| `REDIS_USERNAME` | Optional. Redis user |
| `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD`, `RABBITMQ_VHOST` | Broker login and virtual host |
| `COLLECTION_REFERENCE_SYNC_TOKEN` | Must match Collection's value |
| `PAYOUT_IDENTITY_SYNC_TOKEN` | Must match Payout's value |
| `FINANCE_REFERENCE_SYNC_TOKEN` | Must match Finance's value |
| `SIGNED_GRANTS_PRIVATE_KEY` | The deploy allows it to be blank, but **set it**: token validation returns 503 without it |
| `NEW_RELIC_LICENSE_KEY` | Optional. Turns on New Relic reporting |
| `AUTH_FIXED_CODE` | Optional and unused. Leave it out |

### Create the signing key

Make one key pair per environment, and keep the private key out of Git:

```bash
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out signed-grants-private.pem
openssl pkey -in signed-grants-private.pem -pubout -out signed-grants-public.pem
```

- The **private** key is `SIGNED_GRANTS_PRIVATE_KEY` here.
- The **public** key is `SIGNED_CLAIMS_PUBLIC_KEY` in Collection, Payout and Finance.

---

## 5. RabbitMQ

Create the virtual host and a user that can configure, write and read in it. Use the same broker,
virtual host and prefix as the communication service.

At startup the service creates these if they are missing, and leaves existing ones unchanged:

- Exchange `<prefix>.communication`
- Queue `<prefix>.communication.requests.v1`, with its `.dlx` and `.dlq`

---

## 6. Other services

| Service | What must be ready |
|---|---|
| Communication service | Running and reading the queue above, before anyone needs to sign in |
| Collection, Payout, Finance | Their addresses and matching tokens. They can be deployed after Identity |
| Gateway | Routes to this service, and the validation call for the other three |

Merchant changes are sent to the other services automatically. Once those services are running, send
each currency and country from an account with permission to do so:

- `POST /api/v1/identity/reference/currencies/{code}/deliver`
- `POST /api/v1/identity/reference/countries/{code}/deliver`

Currency and country IDs must be the same in Identity, Collection and Payout. If they were loaded
separately with different IDs, delivery is refused.

---

## 7. Deployment target

- [ ] Docker network `observability` exists on the host
- [ ] Portainer has a **Git-based** stack from this repo, with compose path
      `docker/docker-compose.yml` and the environment's branch. Its name is not consistent:

| Environment | Stack name |
|---|---|
| Development | `identity-service-development` |
| Production | `stride-identity-service-production` |

- [ ] These GitHub secrets exist: `DOCKER_USERNAME`, `DOCKER_TOKEN`, and `PORTAINER_URL_DEVELOPMENT`
      and `PORTAINER_API_TOKEN_DEVELOPMENT`, or the same two ending in `_PRODUCTION`

The workflows support only `dev` and `prod`. Any other environment, such as staging, also needs changes
to `.github/workflows/ci.yml` (which branch builds its image) and `.github/workflows/deploy.yml` (the
stage list, GitHub Environment, stack name and Portainer secrets it uses).

---

## 8. Deploy and verify

**Development** deploys on every push to `development`. **Production** is manual: push to `main`, wait
for CI to build the image, then run Actions, Deploy from the `main` branch, with stage `prod` and the
**full 40-character** commit SHA.

```bash
BASE=http://<host>:<port>/api/v1

# Database and Redis are reachable. Expected: {"status":"UP"}
curl -s $BASE/actuator/health/readiness

# Security is on. Expected: 401
curl -s -o /dev/null -w '%{http_code}\n' $BASE/identity/auth/me
```

Then sign in with a real account. This proves the tables, Redis, RabbitMQ and the communication
service work together.

| If you see | Check |
|---|---|
| `NAME must be set` during deploy | That value in the stack file or GitHub secrets |
| Startup fails calling `/stride-identity-service/<profile>` | Config Server address and login |
| Startup fails on `communicationQueueSetup` | RabbitMQ address, login, TLS port and permissions |
| Readiness is `DOWN` | The log, for whether the database or Redis failed |
| Sign-in codes never arrive | The communication service, and that `COMMUNICATION_EXCHANGE` has the right prefix |
| `/identity/auth/validate` returns 503 | `SIGNED_GRANTS_PRIVATE_KEY` is missing |
| An API client cannot get a token | Its type does not match `API_CLIENT_ENVIRONMENT` |
| Merchants do not appear in the other services | Their base URLs and sync tokens |

---

## What production still needs

As of 2026-12-21:

- [ ] `docker/stack.prod.env`: `CONFIG_SERVER_URL`, `DB_URL`, `REDIS_HOST`, `RABBITMQ_HOST` and the
      three service addresses are commented out. `RABBITMQ_VHOST` is also needed, as a secret
- [ ] The base schema, which is not in this repo
- [ ] **A way to create the first administrator.** Only `seed.sql` creates one, and it must not be used
      in production
- [ ] **A provider for merchant (KYB) checks.** With the `prod` profile, those checks return "KYB check
      provider is not configured". The `dev` profile uses a local stand-in
- [ ] One agreed port: `docker/stack.prod.env` says `8089`, but the README says `8195`

# How this backend is built

Spring Boot 3.5, Java 25 (`build.gradle.kts`): JPA/Hibernate (`ddl-auto: none` — Hibernate never
touches the schema), Redis (opaque sessions; short-lived signed peer grants are JWTs), RabbitMQ,
Spring Security, Actuator + Micrometer/Prometheus. Lombok 1.18.46 (pinned above Boot's managed
version for JDK 25). One runnable jar (`bootJar`, main class `com.stride.identity.StrideIdentityApplication`);
`docker/Dockerfile` copies it as `app.jar`. Every class lives under `com.stride.identity`.

## Sources of truth

| Need | Read |
|---|---|
| Implemented routes and payloads | Controller and DTO source, plus `postman/stride-identity-service.postman_collection.json` |
| Customer registration and communication contract | `docs/customer-registration.md` |
| Scope and remaining integrations | `docs/onboarding-delivery-status.md` |
| `identity` schema changes | `database/identity_mssql_patch.sql`; cheat sheet at `references/schema.md` |
| Common queries for the rules above | `references/sql-templates.md` |
| A rule-by-rule checklist to implement or review against | `references/onboarding-checklist.md` |
| Envelope, errors, retries and concurrency, audit mechanics | `references/api-conventions.md` |

The old onboarding spec and imported baseline SQL are no longer in this repository. Check current
controllers, entities and the manual SQL Server patch before changing a route or table. The
reference notes below retain some historical design context.

## Package structure (enforced by `ArchitectureTest`)

```
com.stride.identity
├── auth/        authentication only: sign-in, sessions, lockout, password change, token validation,
│                signed grants (layered: config, controller, dto, model,
│                repository, service)
├── merchant/    the onboarding features: capture, profile, list/board, KYB documents, checks and
│                decision, merchant users, API clients (layered: controller, dto, exception, mapper,
│                model, provider, repository, service)
├── user/        back-office users and the role catalogue (layered: controller, dto, repository, service)
├── audit/       the audit log's read routes (flat)
├── reference/   delivery of countries and currencies to Collection, Payout and Finance (flat)
├── platform/    business capabilities several modules use — small, flat packages:
│   ├── person/         Person, PersonRepository, PersonService (find-or-create), NewPerson, PersonMapper,
│   │                   Gender, PersonIdTypes
│   ├── organisation/   Organisation and its address, person, user and product rows, their repositories
│   ├── account/        UserAccount, ApiClient, their repositories, session control
│   ├── accesscontrol/  Role, Permission, RoleAssignment, ActiveRoleAssignments, the authority resolver, Permissions
│   ├── reference/      Country, Currency, Product, StatusCodes
│   ├── audit/          AuditLog, AuditWriter, AuditCreations, AuditAction/EntityType/Fields, AuditEntry
│   ├── notification/   Communication Service payload and transactional RabbitMQ outbox
│   ├── paymentservice/ PaymentServiceClient and its settings, for calls to Collection, Payout and Finance
│   └── security/       AccessSession, HeaderAuthFilter, SecurityConfig, RequestAuthorityResolver
└── shared/      technical plumbing only: web envelope, generic exceptions, Redis, util, validation
```

**The dependency rule** — `ArchitectureTest` (ArchUnit) fails the build on a violation:

- Feature modules (`auth`, `merchant`, `user`, `audit`, `reference`) may use `platform` and `shared`,
  **never each other**.
- `platform` may use `shared`, never a feature module; its capabilities have no cycles.
- `shared` uses nothing in this service.

When a feature module needs something another feature owns, put an interface in `platform` and
let the owner implement it. Example: merchant user administration must end a user's sessions,
which `auth` owns — `platform/account/AccountSessionControl` is the interface, `auth`'s
`AuthAccountSessionControl` implements it, `merchant` calls only the interface.

**Flat or layered:** a feature module starts flat and is split into layers once it passes about ten
classes. Add only the layers it needs. In a layered module, `ArchitectureTest` checks that
controllers are in `controller`, entities in `model` and repositories in `repository`.
Specifications also go in `repository`, and `dto` holds only request and response bodies and list
filters. `platform` packages stay flat.

**Where a new class goes:**

- Used by one feature only → that feature module, in its role package (`controller`, `dto`, ...).
- A business concept more than one module needs (a person, an organisation, an account) →
  `platform/<capability>/`. Don't promote something "in case" — move it when a second module needs it
  (KYB documents and checks stay in `merchant` until another product needs KYC).
- Technical, with no business meaning → `shared`.

**Naming:** one class per file. A body the app sends in ends in `Request`, what it gets back ends
in `Response`; internal value records (e.g. `KybRecords`, `MerchantUserRecord`) have neither suffix and live
in `model` or `service`. A mapper is `<Record>Mapper` with `toNew<Entity>(...)` (request → entity)
and `to<Thing>Response(...)` (entity → response) methods, and no repository calls or rules.

**Method naming:** a bare verb is not descriptive enough on its own — name the object it acts on,
so the name alone tells a reader what happens without reading the body or the javadoc:
`openSession`/`openClientSession` (`SessionService`), `openChallenge`/`verifyChallenge`/
`resendChallengeCode` (`SignInChallengeService`), never `open`/`verify`/`resend`. This is for
service and other internal methods. A controller's route handler is the one exception: it stays
named after its route segment (`login`, `refresh`, `logout`), an already-established, separate
convention.

**DTO shape:** request and response bodies, filters and internal values with more than three
fields are classes, not records: responses and values are `@Value @Builder` (or `@Getter
@Builder`), request bodies add `@Jacksonized` so Jackson binds through the builder and the strict
settings (unknown field, scalar coercion) still apply. Validation annotations go on the fields.
List filters extend `shared/dto/ListFilter` (`@SuperBuilder`) and add only the id and status
filters an index serves; `search` is a prefix match, and each list has one fixed order on an
indexed column.

**Audit goes through `AuditWriter`.** A `@Transactional` service method that changes rows calls
`AuditWriter.record(AuditEntry.performedBy(actor).action(...).aboutMerchant(id)...build())` after the
change. The row joins that transaction, so it commits or rolls back with the change, and a failed
audit write fails the whole call. Without `@Transactional` on the service method, the row gets its
own transaction and can outlive a failed change. Never save an `AuditLog` row directly.

## Auth: this service is the platform's Central Authentication (decided 2026-11-18)

The spec's `Authorization: Bearer <token>` is an **opaque token**: `platform/security/HeaderAuthFilter`
validates it against a Redis-backed session (`RedisUtil`/`RedisKeys`, no JWT), then
`RequestAuthorityResolver` resolves the signed-in user's permission codes for the request and
populates the security context — which is what makes `@PreAuthorize(Permissions.CAN_EDIT_MERCHANT)`
work. This service is the platform's **Central Authentication service** for both principal types in
`identity.sql` — `user_account` (every `user_type`) and `api_client`. Collection and payout now
depend on this service to authenticate their own callers; this service no longer just checks
permissions for its own onboarding routes. See `references/api-conventions.md` → Authentication for
what's confirmed and what's still open (token validation story for other services, scopes an API
client's token carries) — don't design those from guesswork.

Secrets: every hash this service produces (`password_hash`, `pin_hash`, `client_secret_hash`,
`client_key_hash`) uses **bcrypt** (decided 2026-11-18) — not argon2id as the spec document still
says in places. See `references/api-conventions.md` → Secrets and passwords.

## Request flow

1. `@RestController` method → `@PreAuthorize` (permission code from `references/api-conventions.md`)
   → `@Valid` request DTO (Jakarta Validation; a failure becomes 422 `VALIDATION` via the shared
   `@RestControllerAdvice`) → service method (`@Transactional`, with `AuditWriter.record`, where it writes) → repository
   (Spring Data JPA) → response DTO, mapped to the spec's exact JSON shape.
2. No idempotency keys or client-supplied versions; concurrent writes to versioned entities use
   JPA `@Version` within `@Transactional` service methods — see `references/api-conventions.md`.
3. A route that needs data from another service (collection, payout) calls out directly or, for
   asynchronous communication requests, writes to `identity_outbox_event` for RabbitMQ publishing
   — never invents a local table standing in for the other service's schema.

## Testing shape

See `references/testing.md`.

## Schema changes

Flyway is `enabled: false`. The live SQL Server `identity` database is changed by hand through
`database/identity_mssql_patch.sql`, which must stay safe to re-run (`IF COL_LENGTH ... IS NULL`
guards). A change this work needs is added there and confirmed with the user — never a column
repurposed or assumed. `src/main/resources/db/migration` holds the earlier MySQL scripts as history.

## Commands

| Task | Command |
|---|---|
| Run the app (profile `local` needs no environment variables) | `./gradlew bootRun` |
| All tests | `./gradlew test` |
| One test class | `./gradlew test --tests "*.ClassName"` |
| The CI gate (what `.github/workflows/ci.yml` runs) | `./gradlew --no-daemon test` |
| Build the jar | `./gradlew bootJar` |

## GitHub

Branches: `main` (production) and `development`; CI runs on pushes to both. Follow the same
account-ownership rule as any `gh` call in this environment: resolve `REPO`/`OWNER` from
`git remote get-url origin` and verify the active `gh` login matches before the first call in a
session; never fall back to a bare `gh` or `gh auth switch` on failure — stop and ask.

```bash
REPO=$(git remote get-url origin | sed -E 's#^.*[:/]([^/]+/[^/]+)$#\1#; s#\.git$##')
OWNER=${REPO%%/*}
GH_TOKEN=$(gh auth token --user "$OWNER") gh api user --jq .login   # must print $OWNER
```

## Reference files

- `references/schema.md`: the identity schema cheat sheet, including the columns the spec needs
  that don't exist yet.
- `references/sql-templates.md`: parameterised queries for the rules that recur across ONB-01…10.
- `references/onboarding-checklist.md`: every validation/business rule as a checklist row.
- `references/api-conventions.md`: envelope, errors, retries and concurrency, audit.
- `references/testing.md`: what to test and at what layer.
- `references/ripple-map.md`: what else moves when this service changes.

# Process flows

How requests actually move through this service, end to end. Each section names the real classes
involved, so a diagram and the source never drift apart — if one looks wrong, `grep` the class
name mentioned next to it. The ONB labels refer to the merchant onboarding routes. Current
scope and remaining integrations are in [`onboarding-delivery-status.md`](onboarding-delivery-status.md),
and customer registration is in [`customer-registration.md`](customer-registration.md).

## Terms used throughout

- **Merchant / organisation** — the same row, two names: `organisation` in the schema
  (`organisation_id`, `Organisation`), "merchant" in routes and the ONB spec. Not two concepts.
- **KYB** — Know Your Business: the compliance check a merchant passes before going live (§5).
- **Feature** — one capability a merchant turns on, `COLLECTION` or `PAYOUT` (`MerchantFeature`),
  each with its own live/suspended state tracked by that feature's own service, not this one.
- **Collection** — a separate service, not part of this codebase: where merchants collect customer
  payments. This service pushes merchant data to it on KYB approval and resync (§5.3), and can
  vouch for a caller to it with a signed token (§4).
- **Payout** — a separate service: pays merchants' beneficiaries out. Same two touchpoints as
  Collection: merchant data pushed on sync (§5.3), callers vouched for with a signed token (§4).
- **Finance** — a separate service: approves payouts and refunds, adjusts the ledger. Same two
  touchpoints as Collection and Payout: merchant data pushed on sync (§5.3), callers vouched for
  with a signed token (§4).
- **BFF** — Backend for Frontend: the gateway/BFF in §4 is the reverse proxy sitting in front of
  Collection, Payout and Finance.
- **Family (token family)** — every access + refresh token pair issued from one login; ending the
  family signs that login out everywhere it was still valid (§2).

## Contents

1. [Request lifecycle](#1-request-lifecycle)
2. [Authentication & sessions](#2-authentication--sessions)
3. [Authorization: permissions and scoping](#3-authorization-permissions-and-scoping)
4. [Peer trust: signed grants](#4-peer-trust-signed-grants)
5. [Merchant onboarding lifecycle](#5-merchant-onboarding-lifecycle)
6. [Merchant users](#6-merchant-users-onb-09)
7. [API clients](#7-api-clients-onb-10)
8. [Audit logging](#8-audit-logging)
9. [Errors and the response envelope](#9-errors-and-the-response-envelope)

---

## 1. Request lifecycle

Every request to `/merchants/**` or `/identity/**` goes through the same stack before it reaches a
controller method: one `HeaderAuthFilter` (there are two security filter chains, `SecurityConfig`,
but they share the same filter and the same logic), then Spring Security's method-security advice
evaluating the controller method's `@PreAuthorize`, then the controller/service/repository call
itself.

```mermaid
flowchart TD
    A[Request arrives] --> B{"Authorization: Bearer &lt;token&gt; present?"}
    B -- no --> C{Route is public?<br/>login, refresh, client-token,<br/>registration, verification, resend}
    C -- yes --> H[Controller runs, anonymous]
    C -- no --> D["401 via SecurityConfig's<br/>authenticationEntryPoint"]
    B -- yes --> E["HeaderAuthFilter looks up<br/>sha256(token) in Redis"]
    E -- "not found / expired / family revoked" --> C
    E -- found --> F["AccessSession set as the<br/>Spring Security principal"]
    F --> G["@PreAuthorize(Permissions.CAN_X)<br/>evaluated against resolved authorities"]
    G -- missing permission --> I["403 via SecurityConfig's<br/>accessDeniedHandler"]
    G -- granted --> H
    H --> J[Service method runs,<br/>@Transactional, AuditWriter.record]
    J --> K["ApiResponse envelope written<br/>(success or GlobalExceptionHandler failure)"]
```

Two things worth noticing:

- **401 and 403 here never reach `GlobalExceptionHandler`.** Both are written directly by
  `ApiExceptionWriter` from inside the filter chain / Spring Security's exception handling, because
  they happen *before* a controller method — and therefore before Spring MVC's exception
  machinery — runs at all. Everything thrown **inside** a controller or service (`NotFoundException`,
  `ValidationException`, business-rule exceptions) goes through `GlobalExceptionHandler` instead.
- **Permissions are per method, not a route table.** There is no central map from URL to required
  permission; each controller method carries its own `@PreAuthorize(Permissions.CAN_...)`, and the
  codes come from `Permissions` and the current controller annotations. `RoleAssignmentAuthorityResolver` (below) is what
  resolves which permission codes the caller actually holds for *this* request.

---

## 2. Authentication & sessions

Sessions are **opaque bearer tokens**, not JWTs — a session token is a random 32-byte value; its
state lives in Redis, keyed by the token's SHA-256 hash, never by the raw token. Human logins receive
an access and refresh token as a *family* (`SessionService`); API clients receive access tokens only.
Logging out or detecting a reused user refresh token kills the relevant family.

### 2.1 Login

`POST /identity/auth/login` → `AuthSessionController.login` → `SignInService.login`.

```mermaid
sequenceDiagram
    participant Client
    participant AuthSessionController
    participant SignInService
    participant SignInLockout
    participant UserAccountRepository
    participant SessionService
    participant Redis

    Client->>AuthSessionController: POST /identity/auth/login {username, password}
    AuthSessionController->>SignInService: login(username, password)
    SignInService->>UserAccountRepository: findByUsername(username)
    SignInService->>SignInLockout: subjectForAccount(accountId), or subjectForIdentifier(username) when unknown
    SignInService->>SignInLockout: requireNotLocked(subject)
    alt already locked
        SignInLockout-->>Client: 423 LockedException
    end
    SignInService->>SignInService: passwordEncoder.matches(password, hash or DUMMY_HASH)
    alt unknown user, wrong password, or account can't sign in
        SignInService->>SignInLockout: recordFailure(subject)
        alt threshold reached this attempt
            SignInLockout-->>Client: 423 LockedException (locked now)
        else below threshold
            SignInLockout-->>Client: 401 UnauthorizedException
        end
    else credentials correct
        SignInService->>SignInLockout: clearFailures(subject)
        SignInService->>SessionService: openSession(accountId)
        SessionService->>Redis: SET access/refresh/family keys (hashed tokens)
        SessionService-->>SignInService: TokenPairResponse
        SignInService-->>Client: 200 {accessToken, refreshToken, passwordChangeRequired}
    end
```

Two deliberate anti-enumeration details in `SignInService`: an **unknown username** is still run
through `passwordEncoder.matches()` against a fixed dummy bcrypt hash (`DUMMY_PASSWORD_HASH`), so
the response takes the same time whether or not the username exists; and an unknown username, a
wrong password, and a real account that simply can't sign in *all* count against the same
`SignInLockout` failure streak and return the same 401 — none of the three ever reveals which case
happened.

### 2.2 Sign-in lockout

Lockout state lives only in Redis and expires on its own — there is no lockout table.

```mermaid
stateDiagram-v2
    [*] --> Clear
    Clear --> Clear: successful login\n(clearFailures)
    Clear --> Counting: failed attempt #1..N-1\n(recordFailure, UnauthorizedException)
    Counting --> Counting: another failed attempt
    Counting --> Clear: successful login\n(clearFailures)
    Counting --> Locked: Nth failed attempt reaches\nAuthProperties.lockoutThreshold\n(LockedException)
    Counting --> Clear: failure counter's own TTL expires\n(lockoutDuration, no action taken)
    Locked --> Clear: lock key's TTL expires\n(lockoutDuration)
    Locked --> Clear: staff calls unlock\n(MerchantUserService.unlock →\nAccountSessionControl.clearSignInLockout)
```

The counting subject (`SignInLockout.subjectFor`) is a hash of the **account id** once the account
is known — so `Admin`, `ADMIN` and `aDmIn` all share one counter — and only falls back to a hash of
the lower-cased username when the account doesn't exist at all.

### 2.3 Token refresh and rotation

`POST /identity/auth/refresh` → `AuthSessionController.refresh` → `SessionService.refreshSession`. This is
the most involved flow in the service, because it has to handle concurrent refreshes from the same
client (e.g. two browser tabs) safely, without either tab getting signed out.

```mermaid
sequenceDiagram
    participant ClientA as Client (tab A)
    participant ClientB as Client (tab B, same refresh token)
    participant SessionService
    participant Redis

    ClientA->>SessionService: refreshSession(token)
    SessionService->>Redis: SETNX refresh-lock (acquired by A)
    ClientB->>SessionService: refreshSession(same token), concurrently
    SessionService->>Redis: SETNX refresh-lock (fails — B waits/polls)
    SessionService->>Redis: spend refresh token, issue new pair
    SessionService->>Redis: seal new pair under rotated-key, TTL = rotation grace
    SessionService-->>ClientA: 200 new {access_token, refresh_token}
    Redis-->>SessionService: B finds the sealed rotated pair within grace
    SessionService-->>ClientB: 200 same new pair A received
```

Rules that fall out of `SessionService`:

- **Rotation is one-shot.** `spendRefreshToken` reads-and-deletes the refresh session atomically; a
  second presentation of the same token after it's gone finds nothing live.
- **A short grace window covers races, not reuse.** For `AuthProperties.rotationGrace`, the just-issued
  pair is kept, encrypted with the *old* refresh token as the key (`RotatedPairCipher`), so a
  concurrent caller holding the same old token — and only that caller — can still decrypt and receive
  it. `requireLiveSuccessor` double-checks the successor session is still live before handing it back,
  so a pair handed out this way can never outlive a logout/revocation that happened in between.
- **Reuse past the grace window means theft, not a race.** Once the rotated/sealed entry has expired,
  presenting the old token again calls `revokeIfReused`, which ends **every session of that user** —
  the assumption being that the legitimate holder would already have the successor pair, so whoever
  is presenting the stale one is not them.
- **Rotation preserves the original refresh expiry.** A family's absolute lifetime is set once, at
  `openSession`, and every rotation keeps the same `refreshExpireAt` — rotating never extends a
  session past its original login.

### 2.4 Logout and change-password

`POST /identity/auth/logout` (optionally `?allDevices=true`) ends the current session's family, and
the refresh token's family too if it belongs to the same user; `allDevices=true` instead calls
`revokeAllSessions`, deleting every family the user has. Unknown/expired/already-revoked tokens are
accepted silently — logout always succeeds.

`POST /identity/auth/change-password` (`PasswordChangeService`) re-checks the current password,
enforces length (12–128 chars) and that the new password differs from the old one, then calls
`revokeAllSessions` on success — **changing your password signs out every device**, including the
one that just changed it; the caller must log in again.

---

## 3. Authorization: permissions and scoping

Two different resolvers read the same underlying data (`ActiveRoleAssignments` →
`role_assignment → role → role_permission → permission`) for two different purposes:

| Resolver | Used for | Reports |
|---|---|---|
| `RoleAssignmentAuthorityResolver` | `@PreAuthorize` on every `/merchants/**` and `/identity/**` route | permission **codes** (`backoffice.merchant.edit`, …) as Spring Security authorities |
| `SessionGrantsResolver` | `/identity/auth/validate` | role **codes** and role **grants** (`{role, organisation_id}`), for the calling service to read from the headers |

```mermaid
flowchart LR
    RA["role_assignment\n(user_account_id, role_id, organisation_id?)"] --> R[role]
    R --> RP[role_permission]
    RP --> P[permission]
    RA -. read by .-> ARA[ActiveRoleAssignments]
    ARA --> RAR[RoleAssignmentAuthorityResolver]
    ARA --> SGR[SessionGrantsResolver]
    RAR -->|permission codes| PA["@PreAuthorize check"]
    SGR -->|role codes + grants| VA["/identity/auth/validate response headers"]
```

The scoping rule is the same in both resolvers: a **global** role assignment
(`organisation_id IS NULL`) always counts, anywhere. A **merchant-scoped** assignment only counts
on that merchant's own routes — `RoleAssignmentAuthorityResolver` pulls the merchant id straight out
of the request path (`/merchants/{id}/...`) with `MERCHANT_ID_IN_PATH` — and only while the user is
still an **active member** of that merchant (`ActiveRoleAssignments.isActiveMemberOf`). A role
assignment scoped to merchant 12 never authorizes anything on merchant 99's routes, no matter what
the permission code is.

API clients hold **no permissions** on these routes at all — `resolveAuthorityCodesForRequest`
returns an empty set immediately when `session.isUser()` is false, and `SessionGrantsResolver`
returns the fixed `NOTHING_GRANTED` snapshot the same way. (API clients get their own roles for a
different purpose — see [§7](#7-api-clients-onb-10).)

---

## 4. Peer trust: signed grants

Collection, Payout and Finance don't call back into this service on every request. Instead, the
gateway/BFF calls `POST /identity/auth/validate?audience=psp.collection` (or `psp.payout` /
`psp.finance`) once per inbound request to those services, and forwards the result as headers.

```mermaid
sequenceDiagram
    participant Gateway as Reverse proxy / gateway
    participant TokenValidationController
    participant SessionGrantsResolver
    participant SignedGrantsSigner
    participant Peer as Collection, Payout or Finance

    Gateway->>TokenValidationController: POST /identity/auth/validate?audience=psp.collection<br/>(Bearer: caller's own session token)
    TokenValidationController->>SessionGrantsResolver: resolveGrants(session)
    SessionGrantsResolver-->>TokenValidationController: roles + role grants
    TokenValidationController->>SignedGrantsSigner: sign(session, "psp.collection", snapshot)
    alt audience not psp.collection, psp.payout or psp.finance
        SignedGrantsSigner-->>Gateway: 422 ValidationException
    else no SIGNED_GRANTS_PRIVATE_KEY configured
        SignedGrantsSigner-->>Gateway: 503 ServiceUnavailableException (fails closed)
    else signing succeeds
        SignedGrantsSigner-->>TokenValidationController: RS256 JWT, 60s TTL
        TokenValidationController-->>Gateway: 200, headers:<br/>X-User-Id, X-User-Roles,<br/>X-User-Grants, X-User-Grants-Signed
        Gateway->>Peer: forwards request with those headers<br/>(overwriting any incoming X-User-* first)
        Peer->>Peer: SignedGrantsVerifier checks signature,<br/>audience and expiry
    end
```

Why this shape, specifically:

- **The JWT is audience-locked.** A token signed for `psp.collection` is rejected by Payout's or
  Finance's verifier, and the same the other way round — `aud` is checked on every side.
- **60 seconds, not a session-length TTL.** `SignedGrantsSigner.TOKEN_LIFETIME` is intentionally
  short: it only needs to survive the single request it's forwarded with, so a leaked token is
  useless almost immediately.
- **Fails closed, never open.** With no private key configured, `requireSigningKey()` throws 503
  rather than returning a request the peer would otherwise be unable to verify — there is no
  fallback to "send it unsigned."
- **The gateway is a trust boundary this service assumes, not one it enforces.** This endpoint
  trusts whatever `Authorization: Bearer` session the *caller* already has; it's the reverse proxy's
  job to pick the right `audience` per destination and to strip/overwrite any `X-User-*` header a
  client tried to forge before this call ever happens. This service only ever authenticates the
  session token — see [§1](#1-request-lifecycle) — and signs what that session is entitled to.

---

## 5. Merchant onboarding lifecycle

A merchant ("organisation") moves through a small number of states, each driven by one of the
flows below. `MerchantStatusCalculator` (covered last in this section) never stores these as
columns — `stage` and `effective_status` are computed fresh on every read.

```mermaid
stateDiagram-v2
    [*] --> CAPTURED: MerchantCaptureService.create\n(ONB-02)
    CAPTURED --> KYB_IN_REVIEW: first document uploaded\n(MerchantDocumentService.upload, ONB-04)
    KYB_IN_REVIEW --> KYB_IN_REVIEW: more documents / checks recorded
    KYB_IN_REVIEW --> ACTIVE: KybDecisionService.decide(APPROVE)\n(ONB-05) — all docs reviewed,\nall latest checks PASS
    KYB_IN_REVIEW --> REJECTED: KybDecisionService.decide(REJECT)\n(ONB-05)
    ACTIVE --> CONFIGURING: KYB active, no feature live yet
    CONFIGURING --> LIVE: a feature is ACTIVE, synced,\nand confirmed live by its owning service
    ACTIVE --> CLOSED: organisation soft-deleted
    REJECTED --> CLOSED: organisation soft-deleted
    LIVE --> CLOSED: organisation soft-deleted
```

### 5.1 Capture — `POST /merchants` (ONB-02)

`MerchantCaptureService.create`, one transaction:

```mermaid
sequenceDiagram
    participant Client
    participant MerchantCaptureService
    participant OrganisationRepository
    participant AuditWriter

    Client->>MerchantCaptureService: create(request, actor)
    MerchantCaptureService->>MerchantCaptureService: validate organisation_type, address types,\nperson codes (MerchantInputValidator)
    MerchantCaptureService->>MerchantCaptureService: require known country_code
    MerchantCaptureService->>OrganisationRepository: findFirstByCountry_IdAndRegistrationNumber...
    alt registration number already used in that country
        OrganisationRepository-->>Client: DuplicateMerchantException (includes existing merchant id)
    else unique
        MerchantCaptureService->>OrganisationRepository: save new Organisation (status PENDING)
        MerchantCaptureService->>MerchantCaptureService: start KYB row (organisation_product, PENDING)
        MerchantCaptureService->>MerchantCaptureService: save addresses
        MerchantCaptureService->>MerchantCaptureService: save/link people (findOrCreate by person)
        MerchantCaptureService->>AuditWriter: record(MERCHANT_CREATED)
        MerchantCaptureService-->>Client: 200 full merchant profile
    end
```

The actor who performs this call is the one `KybDecisionService` will later block from approving
this same merchant's KYB — see §5.3.

Capture sends nothing to Collection, Payout or Finance, and neither does an edit to a still-`PENDING`
merchant's trading name, email or country (`MerchantUpdateService.update`) — the merchant's first
automatic send happens at KYB approval; see §5.3.

### 5.2 Documents and checks — `/merchants/{id}/...` (ONB-04)

`MerchantDocumentService` never stores a file — the portal uploads to document storage itself and
registers only the resulting URL and metadata here (`upload`). A document is owned either by the
merchant itself (`ORGANISATION`) or by one of its already-linked people (`PERSON`); the service
checks person-linkage and allowed MIME types before saving. `review` moves a document from
`UPLOADED` to `ACCEPTED` or `REJECTED` exactly once — reviewing an already-reviewed document is a
validation error, not a silent overwrite. KYB checks (`KybCheckRequest`, manual or run) attach to a
subject (`ORGANISATION`, `PERSON` or `DOCUMENT`) the same way.
Person-owned documents are shared across merchants linked to that person; organisation-owned
documents remain private to their merchant.

### 5.3 KYB decision — `POST /merchants/{id}/kyb` (ONB-05)

The highest-stakes single call in the service, and the one with the most rules stacked on it.

```mermaid
flowchart TD
    Start([decide request]) --> Maker{"Caller wrote this merchant's\nMERCHANT_CREATED audit row?"}
    Maker -- yes --> MakerBlock["403 KYB_MAKER_CHECKER\n(requireCheckerIsNotMaker)"]
    Maker -- no --> Pending{KYB status is still PENDING?}
    Pending -- no --> AlreadyDecided["422 'KYB has already been decided'"]
    Pending -- yes --> Decision{request.decision}
    Decision -- REJECT --> Reason{"reason provided?"}
    Reason -- no --> ReasonErr["422 ReasonValidator"]
    Reason -- yes --> DoReject["KYB -> REJECTED\n(merchant stays as-is)"]
    Decision -- APPROVE --> Blockers{"Every document reviewed?\nEvery subject's latest check PASS?"}
    Blockers -- no --> Blocked["422 KYB_BLOCKED\nwith one field error per blocker"]
    Blockers -- yes --> DoApprove["KYB -> ACTIVE\nmerchant -> ACTIVE"]
    DoReject --> Audit[AuditWriter.record\nKYB_REJECTED]
    DoApprove --> Audit2[AuditWriter.record\nKYB_APPROVED]
    Audit2 --> Sync[MerchantSyncService.sendAfterCommit\nmerchant's first automatic send]
    Audit --> Done([return refreshed profile])
    Sync --> Done
```

Implementation notes that matter if you touch this method:

- **Maker≠checker is checked first**, before even loading the KYB row — a maker gets the same 403
  whether or not the KYB would otherwise be approvable.
- **"Latest check" is positional, not timestamp-compared.** `KybRecordLoader` returns checks newest
  first, so `subjectsWhoseLatestCheckDidNotPass` just takes the first check seen per
  `subjectType:subjectId` pair as authoritative and ignores any earlier ones for that subject.
- **Concurrent decisions are serialised by a row lock.** The decision loads the KYB row with
  `PESSIMISTIC_WRITE`, so a second decision on the same merchant waits, then finds the row no
  longer `PENDING` and is refused. There are no JPA `@Version` fields.
- Approving does **two** writes in the same transaction: the KYB product row and the merchant
  (`Organisation`) row both flip to `ACTIVE`.
- **Approval is what sends the merchant anywhere.** Capture and pre-approval edits send nothing
  (§5.1); `sendAfterCommit` here is the merchant's first automatic send to Collection, Payout and
  Finance. A manual resync (`backoffice.merchant.sync`, `POST /merchants/{id}/resync`) follows the same
  rule and is refused with 422 `MERCHANT_NOT_ACTIVE` before approval.

### 5.4 Derived status — `MerchantStatusCalculator`

`stage` and `effective_status` shown on every merchant read are pure functions over already-stored
facts (KYB status, document count, feature states) — there is no stored "stage" column to drift out
of sync.

```mermaid
flowchart TD
    S0([inputs: kyb status, document count,\nfeature states]) --> S1{kyb == PENDING?}
    S1 -- yes --> S2{any document uploaded?}
    S2 -- no --> CAPTURED
    S2 -- yes --> KYB_IN_REVIEW
    S1 -- no, ACTIVE --> S3{any feature LIVE\nin its owning service?}
    S3 -- yes --> LIVE
    S3 -- no --> CONFIGURING
    S1 -- no, REJECTED/other --> CONFIGURING

    E0([inputs: deleted, organisation status,\nkyb status, feature states]) --> E1{deleted?}
    E1 -- yes --> CLOSED
    E1 -- no --> E2{organisation.status != ACTIVE?}
    E2 -- yes --> E3[pass organisation.status through]
    E2 -- no --> E4{kyb.status != ACTIVE?}
    E4 -- yes --> KYB_PENDING
    E4 -- no --> E5{any feature not SUSPENDED?\n(no features yet counts as "not suspended")}
    E5 -- yes --> ACTIVE
    E5 -- no, all suspended --> SUSPENDED
```

A subtlety the tests (`MerchantStatusCalculatorTest`) pin down deliberately: a merchant with KYB
`ACTIVE` but **zero features configured yet** reads `effective_status = ACTIVE` (an empty set is not
"every feature suspended") but `stage = CONFIGURING` (there's no named stage for "nothing exists
yet" — it falls into the same bucket as "a feature exists but isn't live").

---

## 6. Merchant users (ONB-09)

A "merchant user" is a staff/portal login **scoped to one merchant** — technically an
`organisation_user` link between a `user_account` and an `Organisation`, carrying its own
`role_assignment` rows for that merchant. An existing person and merchant account are matched by
email; a conflicting phone match is rejected. One person may be linked to several merchants.

```mermaid
sequenceDiagram
    participant Staff as Staff caller (backoffice.merchant.edit)
    participant MerchantUserService
    participant MerchantUserCredentialsNotifier
    participant AccountSessionControl

    Staff->>MerchantUserService: create(merchantId, request, actor)
    MerchantUserService->>MerchantUserService: findOrCreatePerson (by email; reject conflicting phone)
    MerchantUserService->>MerchantUserService: findOrCreateAccount
    alt account already linked to this merchant
        MerchantUserService-->>Staff: 422 duplicate
    else new account needed
        MerchantUserService->>MerchantUserService: generate password; bcrypt-hash it; account is ACTIVE,<br/>passwordChangeRequired = true
        MerchantUserService->>MerchantUserCredentialsNotifier: sendCredentials(username, password, email, phone)
        MerchantUserCredentialsNotifier->>MerchantUserCredentialsNotifier: queue communication.requested —<br/>SMS if a phone number is on file, else email
    end
    MerchantUserService->>MerchantUserService: create organisation_user link + role_assignment rows
    MerchantUserService-->>Staff: 201 merchant user
```

Every access-affecting change — role update, `changeStatus` (suspend/reactivate), `remove`,
`requirePasswordChange`, and `resendCredentials` — revokes Redis sessions during the database
transaction. If Redis is unavailable, the write fails and the database transaction rolls back.
Permission checks also read current database roles and membership on each request.
`resendCredentials` also generates and
delivers a fresh password the same way `create` does, for a merchant user who lost theirs; it
requires an `ACTIVE` link. `unlock` clears a sign-in lockout (§2.2) without touching sessions,
since a locked-out user has no session to revoke yet.

---

## 7. API clients (ONB-10)

A merchant's machine credentials for calling Collection/Payout — not a human login. Only a bcrypt
hash of the client secret is ever stored (`ApiClient.clientSecretHash`); the plaintext secret
exists only in the single `create`/`rotate` response that generates it (`ApiClientSecretResponse`).

```mermaid
sequenceDiagram
    participant Staff
    participant MerchantApiClientService
    participant ApiClientRepository

    Staff->>MerchantApiClientService: create(merchantId, request, actor)
    MerchantApiClientService->>MerchantApiClientService: validate environment (SANDBOX or LIVE)
    alt environment == LIVE
        MerchantApiClientService->>MerchantApiClientService: requireActiveFeature(merchantId)
        Note over MerchantApiClientService: at least one Collection/Payout feature<br/>must already be ACTIVE — a live client is\nuseless before that
    end
    MerchantApiClientService->>MerchantApiClientService: generate 32-byte secret, bcrypt-hash it
    MerchantApiClientService->>ApiClientRepository: save (client_key = env_mMerchantId_hex, hash only)
    MerchantApiClientService->>MerchantApiClientService: assign requested roles (MERCHANT_VIEWER / MERCHANT_MAKER)
    MerchantApiClientService-->>Staff: 201 {client, secret}  — secret shown once, never again
```

**Rotation keeps the old secret alive for `PREVIOUS_SECRET_GRACE` (24h)** after a new one is issued
— the previous hash and its own expiry move to `previousSecretHash`/`previousSecretExpiresAt`
rather than being discarded outright, so an in-flight caller using the old secret has a day to pick
up the new one before it's cut off. `changeStatus` enforces one extra rule in the reverse direction:
reactivating a client in the `LIVE` environment re-checks `requireActiveFeature`, in case the
merchant's only live feature was suspended while the client itself was suspended.

An API client exchanges its key and secret at `POST /identity/auth/client-token` for a bearer
access token without refresh. Identity accepts only clients matching the deployment's configured
environment. The API gateway owns IP allowlists. `/validate` resolves
the client's current merchant-scoped roles and signs them for Collection or Payout. Rotation,
suspension and revocation revoke all of that client's access-token families.
`POST /identity/auth/client-logout?allDevices=true` lets a client end all its own sessions.

---

## 8. Audit logging

Audited merchant writes (capture, documents, KYB decisions, merchant users and API clients) write
an `audit_log` row in the *same* transaction as the
change it describes — a failed call writes nothing, and a row can never commit without its change
or vice versa.

```mermaid
sequenceDiagram
    participant Controller
    participant Service as "@Transactional service method"
    participant AuditWriter
    participant DB as audit_log table

    Controller->>Service: call service.method(..., actor)
    Service->>Service: business logic + entity writes
    Service->>AuditWriter: record(AuditEntry.performedBy(actor)...)
    AuditWriter->>DB: saveAndFlush (joins the service's transaction)
    alt write fails
        AuditWriter-->>Service: exception propagates — the whole transaction rolls back
    else write succeeds
        DB-->>Controller: change and audit row commit together
    end
```

The actor is set on the entry itself (`AuditEntry.performedBy(actor)`); no entry means a system write.
`AuditWriter.record` is `@Transactional`: it joins the caller's transaction, which is what keeps the
row and the change together, so call it from the service method that makes the change. A caller
without a transaction (an on-demand reference delivery, for example) gets one of its own.

---

## 9. Errors and the response envelope

Every response, success or failure, is one shape (`ApiResponse<T>`):

```json
{ "resultCode": 200, "success": true,  "message": "OK", "data": { /* ... */ } }
{ "resultCode": 422, "success": false, "message": "...", "data": null,
  "errorCode": "KYB_BLOCKED", "errors": [ { "field": "checks.17", "code": "INVALID", "message": "Resolve this check." } ] }
```

`errorCode` and `errors` are only ever present on a failure (`@JsonInclude(NON_NULL)`); `errors` is
further only populated for field-level validation problems (422), never for a 403/404/503 that has
no field to point at. Two different mechanisms write this same shape depending on *where* the
failure happens — see [§1](#1-request-lifecycle):

| Failure happens... | Written by |
|---|---|
| In the security filter chain (no/bad token, missing permission) | `ApiExceptionWriter`, called directly from `SecurityConfig`'s `authenticationEntryPoint` / `accessDeniedHandler` |
| Inside a controller or service method | `GlobalExceptionHandler`, via Spring MVC's normal exception resolution |

`message` is always safe to show a caller — it is never a stack trace, a SQL error, or anything
containing a secret; business methods construct it explicitly (e.g. `ValidationException.field(...)`)
rather than ever passing a lower-level exception's own message through.

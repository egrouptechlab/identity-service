# Onboarding delivery status

This note records the current identity-service scope and remaining integration work. The
customer and communication contract is in `customer-registration.md`; runnable requests are in
`postman/stride-identity-service.postman_collection.json`.

| Area | Current state | Next work |
| --- | --- | --- |
| ONB-01 list, board, options | Routes and unit tests exist. Stage and merchant code still lack collection/payout signals. | Connect service read adapters; verify filters and JSON against a real database and the portal. |
| ONB-02 and ONB-03 | Profile, capture, update, address and person routes exist with audit and idempotency. | Verify persistence and JSON against SQL Server and portal. |
| ONB-04 and ONB-05 | Document, check and KYB routes exist with local development storage/check adapters. | Verify maker-checker and file lifecycle against SQL Server; configure production providers. |
| ONB-06 | Unavailable: current peer APIs cannot confirm sync or enforce suspension, and peer services are outside this change by user direction. | Implement the peer contracts as a separate change, then enable identity's feature route. |
| ONB-07 and ONB-08 | Setup is owned by Collection and Payout dashboards, with no onboarding proxy routes. | Peer setup CRUD and validation are separate service work, outside this change. |
| ONB-09 | Merchant user CRUD, role, status, lockout and password-change routes exist. A new user is `ACTIVE` immediately, with `passwordChangeRequired=true`. A generated initial password and username are delivered through `communication.requested` (SMS if a phone number is on file, else email); the user must change the password at first sign-in. Admins can regenerate and resend credentials for an active user. List rows include the real lockout state and audit-derived `createdBy`. Edits check `updatedAt`. | Verify the full dashboard flow with SQL Server, Redis and Communication Service. |
| ONB-10 | API-client management and credential exchange routes exist. Tokens carry current merchant-scoped grants; rotation, suspension and revocation revoke existing tokens. The SQL Server patch drops the legacy API-client allowlist column. | Verify SQL Server, gateway-owned allowlists, and Collection/Payout behavior end to end, including principal attribution. |

## List filters, audit log and list details

Every list route takes the same base parameters: `page`, `pageSize` (1-100, default 25),
`from`/`to` (ISO-8601 instants on `created_at`) and `search`. The order is fixed per list, with `id`
descending as the tie-breaker; there is no `sort` parameter, and one that is sent is ignored.
`search` is a prefix match (`term%`) on one or two indexed columns, never a contains match. Beyond
that, a list filters only on ids and statuses that its indexes serve, and is filtered, sorted and
paged in SQL. The SQL patch adds the indexes these filters need when no index already starts with
the same columns.

| List | Search prefix on | Extra filters | Fixed order |
| --- | --- | --- | --- |
| `GET /audit-logs` | none | `user_account_id`, `api_client_id`, `organisation_id`, `action`, `entity_type`, `entity_id` | newest `created_at` first |
| `GET /merchants` | trading name, registration number | `stage`, `kyb_status`, `country_code`, `status`, `feature` | newest `created_at` first |
| `GET /users` | username | `status` | newest `updated_at` first |
| `GET /merchants/{id}/users` | username | `status` | oldest `created_at` first |
| `GET /merchants/{id}/api-clients` | name, client key | `status`, `environment` | newest `created_at` first |

Every paged response carries `items`, `page`, `pageSize`, `totalItems`, `totalPages` and `totals`.
Totals count by status over the whole list, not the filtered set (stage for merchants). The user
and API-client lists also carry `roles`. Each audit log row names its actor (`userName` or
`apiClientName`, and `actorType` `USER`, `API_CLIENT` or `SYSTEM`) and merchant
(`organisationName`), and carries `oldValues`/`newValues` as stored. Its `totals` are `all`,
`today` and `last7Days` (Africa/Nairobi days). `GET /audit-logs/{id}` returns one row and
`GET /audit-logs/options` the action and entity-type values. Audit routes need `backoffice.audit.view`,
which the SQL patch grants to `STAFF_ADMIN`. Sign-in attempts are not audited, so there is no
failed-login total.

Rows carry the details their tables show:

- **Merchants** (list, board and profile summary): organisation type, email, phone number, country
  name, status and KYB status descriptions, `documentsAwaitingReview`, `peopleCount`, `userCount`
  and `createdBy`. The profile shows each of these once, at the top level.
- **Merchant users:** `username`, `accountStatusDescription` and the `permissions` their roles grant.
- **Staff:** `locked`, `passwordChangeRequired`, the `permissions` their roles grant and `createdBy`.

The portal's staff screen still sends `role_code` and `sort`; neither is offered now, so the screen
should drop the role filter and its sort control.

## Integration decisions and gaps

### Dashboard user management

Identity serves merchant users at `/merchants/{merchantId}/users` and back-office users at `/users`
(formerly `/staff`; the stored values `user_type = 'STAFF'`, `backoffice.staff.manage`, `STAFF_*` audit
actions and the `STAFF` role audience are unchanged).
`GET /roles` returns the role catalogue with `STAFF` or `MERCHANT` audience and permission codes.
`/users` routes require `backoffice.staff.manage`; merchant user writes accept either the back-office
`backoffice.merchant.edit` permission or the merchant-scoped `merchant.user.manage` permission. Resending
credentials, unlocking or forcing a password change on an account that also belongs to another
merchant needs `backoffice.merchant.edit`: a merchant's own admin gets 403.
The manual SQL Server patch seeds `STAFF_ADMIN` and `MERCHANT_ADMIN` grants, but an initial staff
administrator still needs a global `STAFF_ADMIN` role assignment in the target database.

Back-office user creation activates the account, sets `passwordChangeRequired=true`, and emails
the username and a generated initial password. The user must change it at first sign-in.
Back-office user status, roles, and channel changes revoke sessions during the write. Merchant user
role/status updates require the current `updatedAt` from the list response, and every write
returns a JSON envelope, including removal.
The dashboard currently assumes pending accounts and an `invited_by` field. When it is wired to
Identity, change those screens to show an active account awaiting password change and read
`createdBy` for the administrator who created the user. No invitation or acceptance step exists.

### Merchant and setup REST contracts

Merchant synchronization uses REST. Identity does not publish merchant changes to a queue;
`communication.requested` remains the separate notification event.

Identity sends the same merchant JSON to every payment service, at `PUT /internal/identity/merchants/{organisationId}`
with `X-Identity-Service-Token` (the same token per service as reference delivery, from
`stride.reference-sync.*`). Each service keeps the fields it needs and ignores the rest:

| Target | What it keeps |
| --- | --- |
| Collection | Trading name, email, country (resolved by `countryCode`, must be enabled), currency (must exist) and `identityStatus`, on its `merchant` row keyed by `organisationId`. Collection-owned settings (merchant code, MCC) are untouched. |
| Payout | The same fields as Collection, on its own `merchant` row; only `ACTIVE` merchants can pay out. |
| Finance | The trading name on `merchant_map`, for reports, creating the row with no payout merchant yet. `identityStatus` does not change the mapping's status, which alone decides whether payouts may be reserved. |

The merchant is not sent while it is `PENDING`: capturing it, and editing its trading name, email
or country before KYB is decided, send nothing. Its first send is when KYB is approved (`ACTIVE`);
after that, the same trading-name/email/country changes send it again. A rejected KYB leaves the
merchant `PENDING` and sends nothing. Identity has no suspend or close route yet.

How it is sent: after the change commits, Identity calls each configured service's REST API
directly, in the same request. There is no queue or outbox, and a rolled-back change sends nothing.
A service with a blank URL or token is skipped (`NOT_CONFIGURED`). A refused or failed call
(`HTTP_422` for a country or currency the service doesn't have, `UNREACHABLE`, ...) does not fail
the user's request and is not retried: it is logged as `[MerchantSync][Send] merchant not sent to
every service` with each service's result, and the merchant's next change sends it again.

Back-office staff with `backoffice.merchant.sync` can force the same send on demand with
`POST /merchants/{id}/resync`, refused with 422 `MERCHANT_NOT_ACTIVE` while the merchant is still
`PENDING` — the same rule the automatic send follows. The response carries each service's outcome,
so a refused call can be seen without reading the log. This does not change when the automatic send
fires. A resync also logs
its own `[MerchantSync][Resync]` line with the same organisation id, identity status and per-service
results, so operators watching for `[MerchantSync][Send]` failures know where to look for a manual
resync's outcome too.

A database that was already seeded before `backoffice.merchant.sync` existed has no way to grant it until
`database/identity_mssql_patch.sql` is re-run; that file's `backoffice.merchant.sync` block is idempotent
and safe to apply to a running environment.

Deliver the merchant's currency and country (Administration → Reference data) before capturing it;
otherwise Collection and Payout refuse the merchant with 422.

For example, every service receives this JSON for a pending merchant:

```json
{
  "organisationId": 101,
  "tradingName": "Acme Kenya",
  "email": "merchant@example.com",
  "countryId": 1,
  "countryCode": "KE",
  "currencyCode": "KES",
  "identityStatus": "PENDING"
}
```

The reference REST endpoints are separate. Identity sends the same full currency JSON to
Collection, Payout, and Finance: `id`, `currencyCode`, `numericCode`, `name`, and `minorUnits`.
Finance requires `minorUnits`; Collection and Payout currently use the other fields and must
accept and ignore any fields they do not use. The target URL still follows each peer's existing
contract: Collection and Payout use the numeric ID, while Finance uses the currency code.
Identity likewise sends the same full country JSON to Collection and Payout after its currency:
`id`, `countryCode`, `alpha3Code`, `numericCode`, `name`, `currencyCode`, `dialCode`, and
`nationalNumberLength`. Peer availability settings remain owned by each peer.
The delivery endpoint returns each peer's outcome in its response. It records the requester in
`audit_log`; there is no separate delivery-attempt record or polling endpoint.

Collection and Payout own their payment setup APIs. Merchant services, collection-account links,
charges, webhook endpoints, merchant codes, and payout settings are created or edited there by
their dashboards. Identity should not copy those service-owned records into its own database or
send a second write for each dashboard operation. Collection's charge DELETE has no JSON body;
other setup deactivations use the owning service's status update routes.
Shared field names in these APIs do not make their local IDs, version timestamps, or charge plans
interchangeable. They are not part of the Identity merchant snapshot.

- `/identity/auth/validate` now signs a 60-second RS256 grant JWT for an explicit Collection or
  Payout audience. The private key is supplied through `SIGNED_GRANTS_PRIVATE_KEY`; the peer
  public key and `require-signed-grants` settings must be configured at deployment. Peer services
  were not edited. The proxy must overwrite all `X-User-*` headers.

- Document storage and automated checks will start with local development adapters. Production
  storage/provider endpoints and credentials still need to be supplied before deployment.
- Collection and payout sync should be determined through service read endpoints once they exist.
  This change does not edit peer services or expose setup proxy routes. Their dashboards call the
  owning services directly.
- The app targets SQL Server. `database/identity_mssql_patch.sql` is the manual schema patch;
  the old MySQL migrations are archival. The patch was applied and rerun successfully against the
  local SQL Server `identity` database on 2026-12-12. Constraints passed validation. Application
  persistence and transaction behavior still need integration verification.
- Shared customer registration is available at `/identity/customers/register` and `/identity/customers/verify`.
  Pending accounts can request a replacement code; signed-in merchant and ops users can attach a
  customer profile to their existing account through `/identity/customers/enroll`. Product enrollment
  and KYC remain product-owned and must be specified before customer access to a product is granted.
- Communication requests use the same `communication.requested` payload and RabbitMQ exchange as
  Collection. Identity stores an `identity_outbox_event` row in the business transaction and retries
  unconfirmed or unroutable messages. Like Collection, it creates the exchange and
  `<exchange>.requests.v1` queue (with its dead-letter queue) at startup when they are missing, and
  leaves existing ones as they are. Configure the stage-specific broker and exchange before deployment.
- The legacy MERL code was removed on 2026-11-25; every class now lives under `com.stride.identity`.

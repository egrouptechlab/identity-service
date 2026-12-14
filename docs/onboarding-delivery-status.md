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

Every list route takes the same base parameters: `page`, `pageSize` (1-100, default 25), `sort`
(`field:asc` or `field:desc`), `from`/`to` (ISO-8601 instants on `created_at`) and `search`.
`search` is a prefix match (`term%`) on one or two indexed columns, never a contains match. Beyond
that, a list filters only on ids and statuses that its indexes serve, and is filtered, sorted and
paged in SQL. The SQL patch adds the indexes these filters need when no index already starts with
the same columns.

| List | Search prefix on | Extra filters | Sorts |
| --- | --- | --- | --- |
| `GET /audit-logs` | none | `user_account_id`, `api_client_id`, `organisation_id`, `action`, `entity_type`, `entity_id` | `created_at` (default desc), `action`, `id` |
| `GET /merchants` | trading name, registration number | `stage`, `kyb_status`, `country_code`, `status`, `feature` | `created_at` (default desc), `trading_name`, `stage` |
| `GET /users` | username | `status` | `updated_at` (default desc), `created_at`, `username`, `status` |
| `GET /merchants/{id}/users` | username | `status` | `created_at` (default asc), `updated_at`, `status` |
| `GET /merchants/{id}/api-clients` | name, client id | `status`, `environment` | `created_at` (default desc), `name`, `status` |

Every paged response carries `items`, `page`, `pageSize`, `totalItems`, `totalPages` and `totals`.
Totals count by status over the whole list, not the filtered set (stage for merchants). The user
and API-client lists also carry `roles`. Each audit log row names its actor (`userName` or
`apiClientName`, and `actorType` `USER`, `API_CLIENT` or `SYSTEM`) and merchant
(`organisationName`), and carries `oldValues`/`newValues` as stored. Its `totals` are `all`,
`today` and `last7Days` (Africa/Nairobi days). `GET /audit-logs/{id}` returns one row and
`GET /audit-logs/options` the action and entity-type values. Audit routes need `psp.audit.view`,
which the SQL patch grants to `STAFF_ADMIN`. Sign-in attempts are not audited, so there is no
failed-login total.

Rows carry the details their tables show:

- **Merchants** (list, board and profile summary): organisation type, email, phone number, country
  name, status and KYB status descriptions, `documentsAwaitingReview`, `peopleCount`, `userCount`
  and `createdBy`. The profile shows each of these once, at the top level.
- **Merchant users:** `username`, `accountStatusDescription` and the `permissions` their roles grant.
- **Staff:** `locked`, `passwordChangeRequired`, the `permissions` their roles grant and `createdBy`.

The portal's staff screen still sends `role_code` and sorts by `name`; neither is offered now
(`name:asc` is a 422), so the screen should sort by `username` and drop the role filter.

## Integration decisions and gaps

### Dashboard user management

Identity serves merchant users at `/merchants/{merchantId}/users` and back-office users at `/users`
(formerly `/staff`; the stored values `user_type = 'STAFF'`, `psp.staff.manage`, `STAFF_*` audit
actions and the `STAFF` role audience are unchanged).
`GET /roles` returns the role catalogue with `STAFF` or `MERCHANT` audience and permission codes.
`/users` routes require `psp.staff.manage`; merchant user writes accept either the back-office
`psp.merchant.edit` permission or the merchant-scoped `merchant.user.manage` permission. Resending
credentials, unlocking or forcing a password change on an account that also belongs to another
merchant needs `psp.merchant.edit`: a merchant's own admin gets 403.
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

Merchant and setup synchronization uses REST. Identity does not publish these changes to a queue;
`communication.requested` remains the separate notification event.

| Target | Existing REST contract | Identity integration gap |
| --- | --- | --- |
| Payout | `PUT /internal/identity/merchants/{organisationId}` accepts `tradingName`, `email`, `countryCode`, `currencyCode`, and `identityStatus`. The same request creates or updates its local merchant. | Identity does not yet call this endpoint after capture, profile/country changes, KYB decisions, or later status changes. |
| Collection | `POST /config/merchants` accepts `organisationId`, `tradingName`, `email`, `countryId`, and `identityStatus`; `PATCH /config/merchants/{merchantId}/profile` replaces the identity-owned fields and requires the local merchant ID and current `updatedAt`. These are dashboard routes. | There is no dedicated Identity REST upsert by organisation ID. The `merchant.feature.changed` DTO and service are not a REST endpoint and must not be treated as the selected transport. |
| Finance | No merchant creation/update REST endpoint exists. Its merchant mapping is established from payment and payout activity. | Define a Finance REST contract only if Finance needs merchant provisioning before the first transaction. |

The intended merchant contract is one Identity-owned snapshot for both create and update:
`organisationId`, `tradingName`, `email`, `countryId`, `countryCode`, `currencyCode`, and
`identityStatus`. Each target may ignore fields it does not use. Payout's existing upsert can
consume the fields it needs; Collection needs an internal upsert keyed by `organisationId` that
accepts this snapshot. Its current dashboard create and profile update routes cannot serve as
the shared upsert contract. Finance has no merchant sync REST interface, so no merchant snapshot
is delivered there today. No merchant sync call has yet been wired in Identity.

Create, profile update, approval, suspension, and closure should all use that full snapshot with
the current `identityStatus`; a status-only or delete-shaped body would create a second contract.
For example, both Collection and Payout should receive this exact JSON for a pending merchant:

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

The peer decides which fields to persist. For a later change, Identity sends all seven fields
again and changes only their values. Reference currency and country delivery must succeed before
a merchant is sent to a peer that resolves those references.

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
  unconfirmed or unroutable messages. Configure the stage-specific broker and exchange before deployment.
- The legacy MERL code was removed on 2026-11-25; every class now lives under `com.stride.identity`.

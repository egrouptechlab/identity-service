# Merchant Onboarding API — Backend Spec

Nov 12, 2026 · @Gitau Mwangi

Every onboarding route below is live in the portal's mock BFF (`src/lib/mock-api/routes/merchants.ts`, `merchant-setup.ts`, `merchant-access.ts`). The Spring Boot BFF replaces it and must return exactly these payloads, so the portal switches over with no front-end change.

**Sections:** Conventions · Domain model · Merchants and KYB (ONB-01 to ONB-06) · Setup and access (ONB-07 to ONB-10) · Permissions and audit · Open questions.

## Overview

The portal calls one API, the **portal BFF**. For onboarding the BFF checks the caller's permission, validates the body, writes the audit row and calls the identity, collection and payout services. The portal never calls those services directly.

| Area | Spec ids | What staff do |
| --- | --- | --- |
| Register and board | ONB-01, ONB-02 | Find merchants by stage, KYB status, country; see each one's effective status |
| Capture | ONB-03 | Create the organisation with its addresses and people |
| Documents and checks | ONB-04 | Upload KYB documents, accept or reject them, run or record checks |
| KYB decision | ONB-05 | Approve or reject, maker-checker enforced |
| Features | ONB-06 | Enable, suspend or reactivate Collection and Payout |
| Collection setup | ONB-07 | Merchant code, services, fee plans, paybill links |
| Payout setup | ONB-08 | Limits, approvals, fee plans, settlement accounts, payouts on/off |
| Merchant users | ONB-09 | Invite, change roles, suspend, remove, unlock |
| API keys | ONB-10 | Create, rotate, suspend and revoke API clients |

Decided 2026-11-12: the build sits on `identity.sql` as it stands, with only the column additions named in *Setup and access*. Who captured and who approved comes from the audit log, not new columns.

## Conventions

These are the same for every PSP route, onboarding included. Spring Boot notes are in *Implementation notes* at the end of this section.

### Transport

- Base URL from config (`PORTAL_API_BASE_URL`); paths below are relative to it.
- Methods: `GET`, `POST`, `PATCH`, `DELETE`. Every response is JSON, errors included. The portal waits 10 s.
- Request headers: `Authorization: Bearer <token>`, `x-correlation-id: <uuid>` (log it end to end), and `Content-Type: application/json` with a body.

### Response envelope

```json
{ "resultCode": 200, "success": true, "message": "OK", "data": {} }
```

A failure adds `errorCode` and, for field problems, `errors`:

```json
{
  "resultCode": 422,
  "success": false,
  "message": "Check the highlighted fields",
  "errorCode": "VALIDATION",
  "errors": [{ "field": "people.0.email", "message": "Enter a valid email" }],
  "data": null
}
```

`success` is `resultCode < 400`. `message` is shown to users, so write it in plain words. `data` is always present. `errors[].field` is the dotted path of the body key (`addresses.1.city`).

| Status | `errorCode` | When |
| --- | --- | --- |
| 200 / 201 | — | OK / created |
| 401 | — | Missing, expired or revoked token (the portal refreshes once, then signs out) |
| 403 | `FORBIDDEN` | Missing permission |
| 403 | `KYB_MAKER_CHECKER` | The approver captured this merchant |
| 404 | — | Record or route not found |
| 422 | `VALIDATION` | Field rules; `errors[]` names each field |
| 422 | `DUPLICATE` | A unique key exists; `errors[]` names the field, `data.id` the existing record where useful |
| 422 | `UNKNOWN_FIELD` | A body key the route doesn't accept (read-only and display fields included) |
| 422 | feature codes | Business rules, listed with each route (`KYB_BLOCKED`, `FEATURE_NOT_ALLOWED` …) |

### Paged lists

Every list `GET` returns this `data`:

```json
{ "items": [], "page": 1, "pageSize": 25, "totalItems": 132, "totalPages": 6, "totals": {} }
```

### List query params

| Param | Rule |
| --- | --- |
| `page` | ≥ 1, default 1 |
| `pageSize` | 1–100, default 25 |
| `sort` | `field:asc` or `field:desc`, comma-separated; only the fields the route names, any other → 422 |
| `search` | Free text over the list's text fields |
| `from`, `to` | ISO-8601 UTC instants; `from` inclusive, `to` exclusive |
| column filters | Exact match on the columns each route names; anything else → 422 |

`totals` counts the whole list, whatever the filter, for the stat tiles. Never compute them from one page.

### Records

- JSON keys are the owning table's **column names** in `snake_case`, plus read-only display fields the BFF joins in (`owner_name`, `uploaded_by` …). Writing a display field → 422 `UNKNOWN_FIELD`.
- Timestamps ISO-8601 UTC with `Z`; dates `YYYY-MM-DD`. The portal shows East Africa Time.
- Soft-deleted rows (`is_deleted = 1`) never appear.
- Statuses and types are enum strings. The portal maps known values to labels and shows unknown ones as they are.
- Money is a **decimal string of whole currency units**, never a JSON number: `"min_amount": "10"`. Reject `"12,500"`, `"12500.50"`, `"1e3"` with 422.
- Responses never carry `*_hash`, `*_enc`, secrets or credentials, except `client_secret` exactly where ONB-10 says.

### Retries and concurrent edits

- There are no idempotency keys and no version checks (decided 2026-11-24, to keep the backend simple). Requests never send `updated_at`; records still return it.
- A retried write runs again. The portal disables a submit button once it is pressed and never retries a write on its own.
- Two people editing the same record at once: the last save wins. Where two writes could genuinely clash (the KYB decision, a document review), the backend takes a row lock, so they run one after the other.

### Implementation notes (Spring Boot)

- One `ApiResponse<T>` record for the envelope and one `@RestControllerAdvice` mapping exceptions to it; `MethodArgumentNotValidException` → 422 `VALIDATION` with dotted field paths.
- Reject unknown body keys: `spring.jackson.deserialization.fail-on-unknown-properties=true`, mapped to 422 `UNKNOWN_FIELD`.
- Jackson `SNAKE_CASE` naming; `Instant` serialised as ISO with `Z`; money as `BigDecimal` written as a plain string.
- `@PreAuthorize("hasAuthority('psp.merchant.edit')")` per route; the codes are in *Permissions and audit*.

## Domain model

A merchant is an `identity.organisation` with its people, addresses, documents and checks. Its KYB status and its features are `organisation_product` rows; nothing new is added to `organisation`.

| Record | Table | Key facts |
| --- | --- | --- |
| Merchant | `organisation` | `status`: `ACTIVE`, `SUSPENDED`, `CLOSED`; unique `(country_code, registration_number)` |
| KYB | `organisation_product` (product `psp`, `product_role = 'MERCHANT'`) | `status`: `PENDING`, `ACTIVE`, `REJECTED`; reason in `status_description` |
| Feature | `organisation_product` (products `PSP_COLLECTION`, `PSP_PAYOUT`) | `status`: `ACTIVE`, `SUSPENDED`; reason in `status_description` |
| Address | `organisation_address` | One per `address_type` |
| Person link | `organisation_person` → `person` | `relationship`, `position_title`; a person can link to many merchants |
| Document | `kyc_document` | `owner_type` `ORGANISATION` or `PERSON`; `status`: `UPLOADED`, `ACCEPTED`, `REJECTED` |
| Check | `kyc_check` | `subject_type` `ORGANISATION`, `PERSON` or `DOCUMENT`; `result`: `PASS`, `FAIL`, `REVIEW`, `ERROR` |

All tables are in `docs/sql/identity.sql`.

&#91;embedded content: merchant stage · derived on every read, never stored\]

**Stage** is derived on every read. `CAPTURED` = KYB `PENDING` with no documents; `KYB_IN_REVIEW` = `PENDING` with at least one. The KYB decision can be taken in either `PENDING` stage. `CONFIGURING` = a feature exists but none is live. `LIVE` = at least one feature is live in its service:

- **Collection** when the merchant is `ACTIVE`, the feature is `ACTIVE` and synced, and it has an ACTIVE service and an ACTIVE paybill link.
- **Payout** when the merchant is `ACTIVE`, the feature is `ACTIVE` and synced, and `payouts_enabled` is true.

## Merchants and KYB — `/merchants`

Every route needs `psp.merchant.view`; writes need the permission in the Notes column. History is `GET /audit-logs?entity_type=organisation&entity_id=:id`.

| Call | Query or body | Notes |
| --- | --- | --- |
| GET `/merchants/options` | — | Reference lists (below) |
| GET `/merchants` | list params, `stage`, `kyb_status`, `country_code`, `from`, `to`, `search` | Merchant rows. `sort`: `trading_name`, `stage`, `created_at` (default `created_at:desc`). `totals` per stage |
| GET `/merchants/board` | `search`, `country_code` | `{ stages: [{ stage, total, items }] }`, up to 20 rows per stage, newest first |
| GET `/merchants/:id` | — | The profile (below) |
| POST `/merchants` | capture body below | ONB-03, needs `psp.merchant.edit`. 201 with the profile |
| PATCH `/merchants/:id` | any organisation field | Needs `psp.merchant.edit` |
| POST `/merchants/:id/addresses` | one address | Needs `psp.merchant.edit`. Replaces the address of that `address_type` |
| POST `/merchants/:id/people` | one person | Needs `psp.merchant.edit`. A person known by ID, phone or email is reused |
| DELETE `/merchants/:id/people/:linkId` | — | Needs `psp.merchant.edit`. Removes the link, not the person |
| POST `/merchants/:id/documents` | upload body below | ONB-04, needs `psp.merchant.edit`. Status `UPLOADED` |
| GET `/merchants/:id/documents/:docId/file` | — | `{ url }`: the file URL the portal registered at upload |
| POST `/merchants/:id/documents/:docId/review` | `{ decision, reason? }` | Needs `psp.kyb.review` |
| POST `/merchants/:id/checks` | check body below | Needs `psp.kyb.review` |
| POST `/merchants/:id/kyb` | `{ decision, reason? }` | ONB-05, needs `psp.kyb.approve` |
| POST `/merchants/:id/features` | `{ feature, action, reason? }` | ONB-06, needs `psp.feature.manage` |

### Options

```json
{
  "countries": [{ "code": "KE", "name": "Kenya" }, { "code": "UG", "name": "Uganda" }, { "code": "TZ", "name": "Tanzania" }, { "code": "RW", "name": "Rwanda" }],
  "organisation_types": [{ "code": "PRIVATE_COMPANY", "name": "Private limited company" }, { "code": "PUBLIC_COMPANY", "name": "Public company" }, { "code": "SOLE_PROPRIETORSHIP", "name": "Sole proprietorship" }, { "code": "PARTNERSHIP", "name": "Partnership" }, { "code": "NGO", "name": "Non-governmental organisation" }],
  "address_types": [{ "code": "REGISTERED", "name": "Registered office" }, { "code": "OPERATING", "name": "Operating address" }, { "code": "POSTAL", "name": "Postal address" }],
  "relationships": [{ "code": "DIRECTOR", "name": "Director" }, { "code": "BENEFICIAL_OWNER", "name": "Beneficial owner" }, { "code": "SIGNATORY", "name": "Signatory" }, { "code": "CONTACT", "name": "Contact person" }],
  "id_types": [{ "code": "NATIONAL_ID", "name": "National ID" }, { "code": "PASSPORT", "name": "Passport" }, { "code": "ALIEN_ID", "name": "Alien ID" }],
  "document_types": {
    "organisation": [{ "code": "CERTIFICATE_OF_INCORPORATION", "name": "Certificate of incorporation" }, { "code": "CR12", "name": "CR12 (directors and shareholders)" }, { "code": "KRA_PIN_CERTIFICATE", "name": "KRA PIN certificate" }, { "code": "BUSINESS_PERMIT", "name": "Business permit" }, { "code": "BANK_LETTER", "name": "Bank letter" }, { "code": "MEMORANDUM_AND_ARTICLES", "name": "Memorandum and articles" }],
    "person": [{ "code": "NATIONAL_ID", "name": "National ID" }, { "code": "PASSPORT", "name": "Passport" }, { "code": "KRA_PIN_CERTIFICATE", "name": "KRA PIN certificate" }]
  }
}
```

Serve these from config or identity reference tables; the values above are what the portal is tested with.

### Create payloads

`?` marks an optional field (send `null` or leave it out). Lengths are maximums after trimming.

```json
// POST /merchants
{
  "legal_name": "Acme Traders Limited",          // 1–150
  "trading_name": "Acme Traders",                // 1–150
  "organisation_type": "PRIVATE_COMPANY",        // options.organisation_types
  "registration_number": "PVT-2019-001234",      // 1–40, unique with country_code
  "tax_number?": "P051234567X",                  // ≤20
  "email?": "accounts@acme.example",             // ≤254, stored lower-case
  "phone_number?": "254720000001",               // ≤20, E.164 digits
  "website?": "https://acme.example",            // ≤255
  "country_code": "KE",                          // options.countries
  "addresses": [{                                // 0–3, one per address_type
    "address_type": "REGISTERED",
    "address_line1": "Mombasa Road, Plot 12",    // 1–150
    "address_line2?": null,                      // ≤150
    "city": "Nairobi",                           // 1–80
    "region?": null,                             // ≤80
    "postal_code?": "00100",                     // ≤20
    "country_code": "KE"
  }],
  "people": [{                                   // 1–20
    "relationship": "DIRECTOR",                  // options.relationships
    "position_title?": "Managing director",      // ≤80
    "first_name": "Wanjiku",                     // 1–80
    "middle_name?": null,                        // ≤80
    "last_name": "Kamau",                        // 1–80
    "id_type?": "NATIONAL_ID",                   // options.id_types
    "id_number?": "12345678",                    // ≤40, upper-case, no spaces
    "phone_number?": "254722000111",             // ≤20
    "email?": "wanjiku@acme.example"             // ≤254
  }]
}

// POST /merchants/:id/documents
{
  "owner_type": "ORGANISATION",                  // or "PERSON"
  "person_id?": null,                            // required when owner_type = PERSON; a person linked to this merchant
  "document_type": "CR12",                       // options.document_types[organisation|person]
  "document_number?": "CR12-2026-001",           // ≤40
  "file": {                                      // the portal uploads the file to storage first; the backend stores no bytes
    "url": "https://files.example.com/kyb/12/cr12.pdf",  // https, ≤500, unique
    "mime_type": "application/pdf",              // application/pdf, image/jpeg, image/png
    "size_bytes": 182334                         // ≤ 10 485 760
  }
}

// POST /merchants/:id/documents/:docId/review
{ "decision": "REJECTED", "reason": "Copy is unreadable" }

// POST /merchants/:id/checks
{
  "subject_type": "PERSON",                      // ORGANISATION | PERSON | DOCUMENT
  "subject_id": 21,
  "mode": "MANUAL",                              // RUN asks the provider; MANUAL records a result
  "result?": "PASS",                             // MANUAL only: PASS | FAIL | REVIEW | ERROR
  "note?": "ID verified in person at branch"     // MANUAL only: 3–255
}

// POST /merchants/:id/kyb
{ "decision": "APPROVE", "reason": null }

// POST /merchants/:id/features
{ "feature": "COLLECTION", "action": "SUSPEND", "reason": "Chargeback investigation" }
```

### Merchant row

List and board items.

```json
{
  "id": 1,
  "legal_name": "Acme Traders Limited",
  "trading_name": "Acme Traders",
  "registration_number": "PVT-2019-001234",
  "country_code": "KE",
  "merchant_code": "ACME",
  "status": "ACTIVE",
  "kyb_status": "ACTIVE",
  "stage": "LIVE",
  "effective_status": "ACTIVE",
  "features": [{ "feature": "COLLECTION", "status": "ACTIVE" }],
  "document_count": 3,
  "created_at": "2026-03-10T09:00:00Z",
  "updated_at": "2026-03-12T09:00:00Z"
}
```

### Profile — GET `/merchants/:id`

Every row field, plus:

```json
{
  "organisation_type": "PRIVATE_COMPANY",
  "tax_number": "P051234567X",
  "email": "accounts@acme.example",
  "phone_number": "254720000001",
  "website": "https://acme.example",
  "status_description": null,
  "kyb_status_description": null,
  "kyb_decided_by": { "id": 4, "name": "Achieng Odera", "at": "2026-03-12T09:00:00Z" },
  "created_by": { "id": 3, "name": "Brian Otieno", "at": "2026-03-10T09:00:00Z" },
  "addresses": [{ "address_type": "REGISTERED", "address_line1": "Mombasa Road, Plot 12", "address_line2": null, "city": "Nairobi", "region": null, "postal_code": "00100", "country_code": "KE" }],
  "people": [{ "link_id": 7, "person_id": 21, "relationship": "DIRECTOR", "position_title": "Managing director", "first_name": "Wanjiku", "middle_name": null, "last_name": "Kamau", "id_type": "NATIONAL_ID", "id_number": "12345678", "phone_number": "254722000111", "email": "wanjiku@acme.example" }],
  "features": [{ "feature": "COLLECTION", "status": "ACTIVE", "status_description": null, "synced": true }],
  "documents": [{ "id": 3, "owner_type": "ORGANISATION", "person_id": null, "owner_name": "Acme Traders", "document_type": "CR12", "document_number": "CR12-2026-001", "mime_type": "application/pdf", "file_size_bytes": 182334, "status": "ACCEPTED", "status_description": null, "uploaded_by": "Brian Otieno", "reviewed_by": "Achieng Odera", "reviewed_at": "2026-03-11T10:00:00Z", "created_at": "2026-03-10T09:30:00Z", "updated_at": "2026-03-11T10:00:00Z" }],
  "checks": [{ "id": 9, "subject_type": "ORGANISATION", "subject_id": 1, "subject_name": "Acme Traders", "provider": "BUSINESS_REGISTRY", "result": "PASS", "note": null, "checked_by": null, "created_at": "2026-03-11T08:00:00Z" }]
}
```

`checks` are newest first. `checked_by` is the staff member who recorded a manual check, `null` for provider runs. Person details show in full to `psp.merchant.view` (spec X-04).

### Business rules

- **Capture (ONB-03):** `(country_code, registration_number)` is unique → 422 `DUPLICATE` with `data: { "id": <existing merchant> }`. Emails lower-case, phones E.164 digits, ID numbers upper-case without spaces. At most one address per type; at least one person. Creates the organisation, its `psp` `organisation_product` row (`product_role = 'MERCHANT'`, status `PENDING`) and writes `MERCHANT_CREATED`.
- **Documents (ONB-04):** a document belongs to the organisation or one of its linked people. A person document is shared with every merchant to which that person is actively linked; organisation documents remain merchant-specific. PDF, JPEG or PNG, at most 10 MB; the BFF stores the file in object storage and keeps the key, never the bytes in the database. Review needs status `UPLOADED`; a rejection needs a reason (3–255).
- **Checks (ONB-04):** exactly one subject. `RUN` calls the provider and stores its result; `MANUAL` stores `provider = 'MANUAL'` with `result` and `note` (both required).
- **KYB decision (ONB-05):** only while KYB is `PENDING`. 403 `KYB_MAKER_CHECKER` when the caller wrote the `MERCHANT_CREATED` row. Approval → 422 `KYB_BLOCKED` while any document is `UPLOADED` or the latest check of any subject is `FAIL`, `REVIEW` or `ERROR`; `errors[]` lists each blocker. A rejection needs a reason. Approval sets KYB and the organisation `ACTIVE`.
- **Features (ONB-06):** 422 `FEATURE_NOT_ALLOWED` unless KYB and the organisation are both `ACTIVE`. `SUSPEND` and `REACTIVATE` need a reason. Suspending stops new transactions, never ones in flight. A new feature is `synced: false` until its service has the merchant (`identity_synced_at`).

### Derived fields

Computed on read, never stored, never accepted in a body.

| Field | Rule |
| --- | --- |
| `kyb_status` | Status of the merchant's `psp` `organisation_product` row: `PENDING`, `ACTIVE` or `REJECTED`; reason in `kyb_status_description` |
| `stage` | See *Domain model* |
| `effective_status` | `CLOSED` if deleted; else the organisation status if not `ACTIVE`; else `KYB_PENDING` if KYB isn't `ACTIVE`; else `SUSPENDED` when every feature is suspended; else `ACTIVE` |
| `created_by`, `kyb_decided_by` | Actor and time of the `MERCHANT_CREATED` / latest `KYB_APPROVED` or `KYB_REJECTED` audit row |
| `features[].synced` | `true` once the feature's service has set `identity_synced_at` |
| `document_count` | Documents not deleted |
| `owner_name`, `uploaded_by`, `reviewed_by`, `subject_name` | Display joins |

## Setup and access — ONB-07 to ONB-10

**Architecture update (2026-11-23):** ONB-07 Collection setup and ONB-08 Payout setup are
served by their owning services and called directly by their dashboards. The Collection and
Payout routes listed below describe the required setup capabilities, but are not onboarding
proxy routes. ONB-09/10 remain in the onboarding/identity API.

These routes configure a merchant once a feature is on. Every route needs `psp.merchant.view`; writes need the permission in Notes.

Decided 2026-11-12:

- **Setup waits for sync.** Collection and Payout `GET`s answer `{ "synced": false }` until the feature is on and its service has the merchant; any write before then → 422 `SERVICE_NOT_SYNCED`.
- **Copied identity fields are read-only** on both setup screens (`trading_name`, `country_code`, `identity_status`); sending one → 422 `UNKNOWN_FIELD`.
- **New columns (identity):** `role_assignment.organisation_id` (merchant roles are per merchant); `api_client.previous_secret_hash`, `previous_secret_expires_at`, `last_used_at`. No others.
- **API client roles:** `MERCHANT_VIEWER` and `MERCHANT_MAKER` only. Token TTL 300–86 400 s, default 3 600.

### Routes

| Call | Body | Notes |
| --- | --- | --- |
| GET `/merchants/:id/collection` | — | Collection setup, or `{ synced: false }` |
| PATCH `/merchants/:id/collection` | `merchant_code`, `industry_mcc`, `collection_webhook_url` | `psp.merchant.edit` |
| POST `/merchants/:id/collection/services` | service body below | `psp.merchant.edit`. Status `ACTIVE` |
| PATCH `/merchants/:id/collection/services/:serviceId` | same fields except `service_code`, + `status` (`ACTIVE` \| `DISABLED`) | `psp.merchant.edit` |
| POST `/merchants/:id/collection/services/:serviceId/fee-plans` | `fee_plan_id`, `fee_paid_by_customer`, `effective_from`, `effective_to?` | `psp.fee.manage` |
| PATCH `/merchants/:id/collection/services/:serviceId/fee-plans/:assignmentId` | `effective_to` | `psp.fee.manage`. Ends an open window |
| POST `/merchants/:id/collection/paybills` | `collection_account_id`, `accept_merchant_prefix`, `accept_generated_ref` | `psp.merchant.edit`. One link per paybill |
| PATCH `/merchants/:id/collection/paybills/:linkId` | `accept_merchant_prefix`, `accept_generated_ref`, `status` | `psp.merchant.edit` |
| GET `/merchants/:id/payout` | — | Payout setup, or `{ synced: false }` |
| PATCH `/merchants/:id/payout` | `approval_required`, `approval_threshold`, `per_payout_limit`, `daily_limit`, `payout_webhook_url`, `webhook_retry_policy_id` | `psp.merchant.edit` |
| POST `/merchants/:id/payout/fee-plans` | `destination_type` (null = all), `fee_plan_id`, `effective_from`, `effective_to?` | `psp.payout.fee_manage` |
| PATCH `/merchants/:id/payout/fee-plans/:assignmentId` | `effective_to` | `psp.payout.fee_manage` |
| POST `/merchants/:id/payout/settlement-accounts` | beneficiary body below | `psp.merchant.edit`. Created `UNVERIFIED` |
| POST `/merchants/:id/payout/settlement-accounts/:beneficiaryId/name-enquiry` | — | `psp.merchant.edit`. Calls the provider |
| POST `/merchants/:id/payout/settlement-accounts/:beneficiaryId/designate` | — | `psp.merchant.edit`. Replaces the current one for that country |
| POST `/merchants/:id/payout/enabled` | `{ enabled, reason? }` | `psp.payout.enable` |
| GET `/merchants/:id/users` | — | `{ items, roles }` |
| POST `/merchants/:id/users` | invite body below | `psp.merchant.edit`. New `user_account` stays `PENDING` until invitation completion; the merchant link is `ACTIVE` |
| PATCH `/merchants/:id/users/:userId` | `roles[]?`, `job_title?` | `psp.merchant.edit`. Replaces roles at this merchant |
| POST `/merchants/:id/users/:userId/status` | `{ action: SUSPEND \| REACTIVATE, reason }` | `psp.merchant.edit` |
| DELETE `/merchants/:id/users/:userId` | — | `psp.merchant.edit`. This merchant only |
| POST `/merchants/:id/users/:userId/unlock` | — | `psp.merchant.edit`. Clears the sign-in lockout |
| POST `/merchants/:id/users/:userId/resend-invitation` | — | `psp.merchant.edit`. Replaces a pending account's invitation after five minutes |
| POST `/merchants/:id/users/:userId/password-change` | — | `psp.merchant.edit`. Sets `password_change_required` |
| GET `/merchants/:id/api-clients` | — | `{ items, roles }` |
| POST `/merchants/:id/api-clients` | client body below | `psp.merchant.edit`. 201 `{ client, client_secret }` |
| PATCH `/merchants/:id/api-clients/:clientId` | `name?`, `access_token_ttl_seconds?`, `roles?` | `psp.merchant.edit` |
| POST `/merchants/:id/api-clients/:clientId/rotate` | — | `psp.merchant.edit`. `{ client, client_secret }` |
| POST `/merchants/:id/api-clients/:clientId/status` | `{ action: SUSPEND \| REACTIVATE \| REVOKE, reason }` | `psp.merchant.edit`. `REVOKED` is final |

### Create payloads

```json
// POST /merchants/:id/collection/services
{
  "service_code": "ACME_SHOP",                   // ^[A-Z0-9_]{3,40}$, unique per merchant
  "currency": "KES",                             // options.currencies
  "is_default": true,                            // at most one ACTIVE default
  "notify_customer": true,
  "allows_reversal": false,
  "allows_partial_payment": false,
  "allows_overpayment": false,
  "min_amount": "10",                            // whole units, ≥ 1
  "max_amount": "250000"                         // ≥ min_amount
}

// POST /merchants/:id/payout/settlement-accounts
{
  "destination_type": "BANK_ACCOUNT",            // or MOBILE_MONEY
  "country_code": "KE",
  "display_name": "Acme Traders Ltd",
  "bank_code": "01", "account_number": "1234567812",          // BANK_ACCOUNT
  "mobile_provider": null, "phone_number": null               // MOBILE_MONEY
}

// POST /merchants/:id/users
{
  "first_name": "Mwangi", "middle_name": null, "last_name": "Karanja",
  "email": "mwangi.karanja@mail.example",
  "phone_number": "254720100001",
  "job_title": "Managing director",
  "roles": ["MERCHANT_ADMIN", "MERCHANT_CHECKER"]   // merchant roles, ≥ 1
}

// POST /merchants/:id/api-clients
{
  "name": "Acme ERP",
  "environment": "LIVE",                         // SANDBOX | LIVE
  "access_token_ttl_seconds": 3600,              // 300–86 400
  "roles": ["MERCHANT_MAKER"]                    // MERCHANT_VIEWER | MERCHANT_MAKER
}
```

### Collection setup — GET `/merchants/:id/collection`

```json
{
  "synced": true,
  "trading_name": "Acme Traders", "country_code": "KE", "identity_status": "ACTIVE",
  "merchant_code": "ACME",
  "industry_mcc": "5411",
  "collection_webhook_url": "https://acme.example/hooks/collection",
  "updated_at": "2026-03-13T09:00:00Z",
  "services": [{
    "id": 1, "service_code": "ACME_SHOP", "currency": "KES", "is_default": true,
    "notify_customer": true, "allows_reversal": false, "allows_partial_payment": false,
    "allows_overpayment": false, "min_amount": "10", "max_amount": "250000",
    "status": "ACTIVE", "status_description": null, "updated_at": "2026-03-13T09:00:00Z",
    "fee_plans": [{ "id": 1, "fee_plan_id": 1, "fee_plan_code": "COL-STD-KES", "fee_plan_name": "Standard collection (KES)",
      "fee_paid_by_customer": false, "effective_from": "2026-03-13T00:00:00Z", "effective_to": null, "updated_at": "2026-03-13T09:00:00Z" }]
  }],
  "paybills": [{
    "id": 1, "collection_account_id": 1, "shortcode": "400200", "name": "Onwards Collections",
    "provider": "M-Pesa", "accept_merchant_prefix": true, "accept_generated_ref": true,
    "status": "ACTIVE", "updated_at": "2026-03-13T09:00:00Z"
  }],
  "live": true,
  "options": {
    "currencies": ["KES"],
    "paybills": [{ "id": 1, "shortcode": "400200", "name": "Onwards Collections", "provider": "M-Pesa", "currency": "KES" }],
    "fee_plans": [{ "id": 1, "code": "COL-STD-KES", "name": "Standard collection (KES)", "currency": "KES" }]
  }
}
```

### Payout setup — GET `/merchants/:id/payout`

```json
{
  "synced": true,
  "trading_name": "Acme Traders", "country_code": "KE", "identity_status": "ACTIVE",
  "currency": "KES",
  "payouts_enabled": true,
  "approval_required": true,
  "approval_threshold": "50000",
  "per_payout_limit": "150000",
  "daily_limit": "1000000",
  "payout_webhook_url": "https://acme.example/hooks/payout",
  "webhook_retry_policy_id": 1,
  "updated_at": "2026-03-13T09:00:00Z",
  "fee_plans": [{ "id": 1, "destination_type": null, "fee_plan_id": 4, "fee_plan_code": "PAY-STD-KES",
    "fee_plan_name": "Standard payout (KES)", "effective_from": "2026-03-13T00:00:00Z", "effective_to": null, "updated_at": "2026-03-13T09:00:00Z" }],
  "settlement_accounts": [{
    "id": "0193a1c2-7f00-7000-8000-000000000001", "destination_type": "BANK_ACCOUNT", "country_code": "KE",
    "display_name": "Acme Traders Ltd", "bank_code": "01", "bank_name": "KCB Bank", "mobile_provider": null,
    "destination_masked": "••••••7812", "verified_name": "ACME TRADERS LTD", "verification_status": "VERIFIED",
    "verified_at": "2026-03-13T09:05:00Z", "is_settlement_account": true, "status": "ACTIVE", "updated_at": "2026-03-13T09:05:00Z",
    "last_enquiry": { "result": "MATCH", "returned_name": "ACME TRADERS LTD", "match_score": 96, "requested_at": "2026-03-13T09:05:00Z" }
  }],
  "live": true,
  "options": {
    "retry_policies": [{ "id": 1, "code": "STANDARD", "max_attempts": 8 }],
    "fee_plans": [{ "id": 4, "code": "PAY-STD-KES", "name": "Standard payout (KES)", "currency": "KES" }],
    "destination_types": ["MOBILE_MONEY", "BANK_ACCOUNT", "PESALINK_PHONE", "TILL", "PAYBILL"],
    "banks": [{ "code": "01", "name": "KCB Bank", "country_code": "KE" }],
    "mobile_providers": [{ "code": "SAFKE", "name": "M-Pesa", "country_code": "KE" }]
  }
}
```

### Merchant user and API client

```json
// GET /merchants/:id/users → items[]
{
  "id": 3, "user_account_id": 40, "person_id": 101,
  "first_name": "Mwangi", "middle_name": null, "last_name": "Karanja",
  "email": "mwangi.karanja@mail.example", "phone_number": "254720100001",
  "job_title": "Managing director", "status": "ACTIVE", "status_description": null,
  "account_status": "ACTIVE", "locked": false, "password_change_required": false,
  "owner": true, "roles": ["MERCHANT_ADMIN", "MERCHANT_CHECKER"],
  "invited_by": { "id": 3, "name": "Brian Otieno", "at": "2026-03-14T09:00:00Z" },
  "created_at": "2026-03-14T09:00:00Z", "updated_at": "2026-03-14T09:00:00Z"
}

// GET /merchants/:id/api-clients → items[]   (never a hash or secret)
{
  "id": 2, "name": "Acme ERP", "environment": "LIVE", "client_id": "live_acme_8f2c41",
  "access_token_ttl_seconds": 3600,
  "roles": ["MERCHANT_MAKER"], "status": "ACTIVE", "status_description": null,
  "previous_secret_expires_at": null, "last_used_at": "2026-11-11T08:15:00Z",
  "created_at": "2026-03-14T09:00:00Z", "updated_at": "2026-03-14T09:00:00Z"
}

// roles (both lists)
[{ "code": "MERCHANT_ADMIN", "name": "Merchant admin", "description": "Manages users, webhooks and API keys" }]
```

### Business rules

- **Collection (ONB-07):** `merchant_code` matches `^[A-Z][A-Z0-9]{2,7}$`, unique across merchants (422 `DUPLICATE`). `industry_mcc` is 4 digits. Webhook URLs start `https://`. At most one ACTIVE default service. `1 ≤ min_amount ≤ max_amount`. A paybill link needs an ACTIVE paybill and at least one payment method. Fee plan windows on a service don't overlap (422 `FEE_PLAN_OVERLAP`); `effective_to > effective_from`; plan currency = service currency.
- **Payout (ONB-08):** `currency` is the merchant's payout currency, set by the payout service. Limits are whole numbers; `per_payout_limit > 0`; `daily_limit ≥ per_payout_limit`; `approval_threshold` whole or `null` (null = every payout needs approval when `approval_required`). Payout fee plan windows don't overlap per destination type. Only a `VERIFIED` beneficiary can be designated (422 `NOT_VERIFIED`); one ACTIVE settlement account per country. The same destination twice → 422 `DUPLICATE`. Account and phone numbers come back as `destination_masked` only.
- **Name enquiry:** `MATCH` → `VERIFIED`; `PARTIAL_MATCH`, `NO_MATCH` → `NAME_MISMATCH`; `ACCOUNT_NOT_FOUND`, `ERROR` → `FAILED`.
- **Payouts on/off:** enabling needs `identity_status = ACTIVE` (422 `MERCHANT_NOT_ACTIVE`); disabling needs a reason.
- **Users (ONB-09):** roles are merchant roles, at least one (a staff role → 422 `MERCHANT_ROLE_ONLY`). A person with the same email is reused; a phone matching a different person is rejected rather than merged. Inviting an existing user of this merchant → 422 `DUPLICATE`. Suspend and remove act on this merchant's link and role assignments only; suspending needs a reason. `owner` = the user's person is linked as `BENEFICIAL_OWNER`. `invited_by` comes from the `MERCHANT_USER_INVITED` audit row.
- **API keys (ONB-10):** identity generates the secret, returns it once (create and rotate only; it is never shown again) and stores a bcrypt hash. Rotation keeps the old secret valid for 24 h (`previous_secret_expires_at`). `LIVE` only while the merchant has an ACTIVE feature (422 `LIVE_NOT_ALLOWED`). A `REVOKED` client can't be edited, rotated or reactivated. Suspend and revoke need a reason.

## Permissions and audit

The BFF checks the code on every call; the portal hides what a user can't do but is never the check.

### Permission codes

| Code | Allows | Held by |
| --- | --- | --- |
| `psp.merchant.view` | Every onboarding `GET` | Onboarding officer and approver, collections supervisor, payout approver, auditor |
| `psp.merchant.edit` | Capture, edit, documents, users, API keys, collection and payout setup | Onboarding officer and approver |
| `psp.kyb.review` | Document review, checks | Onboarding officer and approver |
| `psp.kyb.approve` | KYB decision | Onboarding approver |
| `psp.feature.manage` | Enable, suspend, reactivate features | Onboarding approver |
| `psp.fee.manage` | Collection fee plan windows | Collections supervisor |
| `psp.payout.fee_manage` | Payout fee plan windows | Payout approver |
| `psp.payout.enable` | Payouts on/off | Payout approver |

Separation of duties: whoever captured a merchant can't decide its KYB, even when they hold `psp.kyb.approve` (403 `KYB_MAKER_CHECKER`).

### Audit events

One `audit_log` row per successful write, in the same transaction: `entity_type = 'organisation'`, `entity_id` = the merchant, `user_account_id` = the caller, with `old_values` and `new_values` as JSON. A failed call writes nothing.

| Action | Written by |
| --- | --- |
| `MERCHANT_CREATED` | POST `/merchants` |
| `MERCHANT_UPDATED` | PATCH `/merchants/:id` |
| `ADDRESS_SAVED` | POST addresses |
| `PERSON_ADDED`, `PERSON_REMOVED` | People |
| `DOCUMENT_UPLOADED`, `DOCUMENT_REVIEWED` | Documents |
| `CHECK_RECORDED` | Checks |
| `KYB_APPROVED`, `KYB_REJECTED` | KYB decision |
| `FEATURE_ENABLED`, `FEATURE_SUSPENDED`, `FEATURE_REACTIVATED` | Features |
| `COLLECTION_SETTINGS_CHANGED`, `COLLECTION_SERVICE_ADDED`, `COLLECTION_SERVICE_CHANGED`, `PAYBILL_LINKED`, `PAYBILL_LINK_CHANGED` | Collection setup |
| `COLLECTION_FEE_PLAN_ASSIGNED`, `COLLECTION_FEE_PLAN_ENDED`, `PAYOUT_FEE_PLAN_ASSIGNED`, `PAYOUT_FEE_PLAN_ENDED` | Fee plan windows |
| `PAYOUT_SETTINGS_CHANGED`, `SETTLEMENT_ACCOUNT_ADDED`, `NAME_ENQUIRY_RUN`, `SETTLEMENT_ACCOUNT_DESIGNATED`, `PAYOUTS_ENABLED`, `PAYOUTS_DISABLED` | Payout setup |
| `MERCHANT_USER_INVITED`, `MERCHANT_USER_INVITATION_RESENT`, `MERCHANT_USER_ROLES_CHANGED`, `MERCHANT_USER_SUSPENDED`, `MERCHANT_USER_REACTIVATED`, `MERCHANT_USER_REMOVED`, `MERCHANT_USER_UNLOCKED`, `MERCHANT_USER_PASSWORD_CHANGE_REQUIRED` | Merchant users |
| `API_CLIENT_CREATED`, `API_CLIENT_CHANGED`, `API_CLIENT_SECRET_ROTATED`, `API_CLIENT_SUSPENDED`, `API_CLIENT_REACTIVATED`, `API_CLIENT_REVOKED` | API keys |

`created_by`, `kyb_decided_by` and `invited_by` are read back from these rows, so write them before the response returns. The merchant's History tab shows these names; keep them exactly.

## Open questions

1. **Lockout storage.** `identity.sql` has no `failed_login_attempts` / `locked_until`. Assumed: the BFF keeps the lockout in Redis, and `/users/:userId/unlock` clears that key. Confirm.
2. **Check providers.** `RUN` needs a provider per subject type (business registry for organisations, ID service for people). Name them and their timeouts; a provider error is stored as result `ERROR`, not a 5xx.
3. **Document storage.** Bucket, key layout and signed-link lifetime for `/file` (the portal assumes about 5 minutes).
4. **Sync signal.** How the BFF learns a feature's service has the merchant (`identity_synced_at`): event, poll or callback.
5. **Dropped for now:** risk rating, check types and the sanctions rule, document hash, issue and expiry dates, ownership percentage. Raise it before adding any of them back.

## Acceptance checklist

- [ ] Every route returns the envelope, including 401, 404 and 5xx
- [ ] Unknown and display fields → 422 `UNKNOWN_FIELD`
- [ ] Field errors carry dotted paths (`people.0.email`)
- [ ] Money fields are strings in and out; fractions and separators rejected
- [ ] Duplicate registration → 422 `DUPLICATE` with the existing id
- [ ] Maker-checker: the capturer gets 403 `KYB_MAKER_CHECKER`
- [ ] Approval with an `UPLOADED` document or a failing check → 422 `KYB_BLOCKED` listing each blocker
- [ ] Features refused before KYB is `ACTIVE`
- [ ] Setup writes refused until synced (`SERVICE_NOT_SYNCED`)
- [ ] Settlement account numbers only ever masked; API secret returned once
- [ ] One audit row per successful write, with the names above
- [ ] List `sort` fields and `totals` match *Merchants and KYB*
- [ ] Portal smoke test passes against the BFF with `PORTAL_API_BASE_URL` pointed at it

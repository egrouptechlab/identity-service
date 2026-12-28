# Identity schema cheat sheet

This is a working cheat sheet for the imported identity database. The original baseline SQL is no
longer in this repository; current additions and removals are in `database/identity_mssql_patch.sql`.
Check entity mappings and the live database before relying on a historical column description.

Every business table has `id`, `created_at`, `updated_at`, `status` and `status_description`, mapped by
`BaseEntity`; `database/identity_common_columns.sql` adds the missing ones with `status` defaulting to `ACTIVE`. Exceptions:
`audit_log`, `identity_outbox_event` and `customer_profile`. A role, permission or role assignment
grants access only while it is `ACTIVE`.

## Core onboarding tables

| Table | Key columns | Notes |
|---|---|---|
| `organisation` | `id`, `legal_name`, `trading_name`, `organisation_type`, `registration_number`, `tax_number`, `email`, `phone_number`, `website`, `country_id` → `country.id`, `status` (default `PENDING`), `status_description`, `version_number` | Unique `(country_id, registration_number)` (`uq_organisation_registration`). The spec's `status` enum is `ACTIVE`, `SUSPENDED`, `CLOSED`; the column default `PENDING` is the DDL's default only — the spec never puts a merchant in `PENDING` organisation status, so treat a row you create as `ACTIVE`-bound once capture completes (see Open question below) |
| `organisation_product` | `id`, `organisation_id`, `product_id` → `product.id`, `product_role`, `status` (default `PENDING`), `status_description`, `version_number` | Unique `(organisation_id, product_id)`. KYB uses `psp`/`MERCHANT`; feature rows use `PSP_COLLECTION` or `PSP_PAYOUT`. The manual patch seeds those product codes. |
| `organisation_address` | `id`, `organisation_id`, `address_type`, `address_line1`, `address_line2?`, `city`, `region?`, `postal_code?`, `country_id` | Unique `(organisation_id, address_type)` — this is *how* "one per address_type" is enforced; a second POST of the same type is an upsert (delete+insert or update), never a second row |
| `organisation_person` | `id`, `organisation_id`, `person_id`, `relationship`, `position_title?` | Unique `(organisation_id, person_id, relationship)`. The link; removing it (`DELETE .../people/:linkId`) deletes this row, never `person` |
| `person` | `id`, `first_name`, `middle_name?`, `last_name`, `date_of_birth?`, `gender?`, `id_type?`, `id_number?`, `id_country_code?`, `id_country_id?` → `country.id`, `phone_number?`, `email?` | Unique `email`, unique `phone_number`, unique `(id_country_code, id_type, id_number)`. **These three uniques are how "a person known by ID, phone or email is reused" (ONB-03) is implemented**: look up by whichever of the three fields is present before inserting |
| `kyc_document` | `id`, `person_id?`, `organisation_id?`, `document_type`, `document_number?`, `file_url`, `mime_type`, `file_size_bytes`, `reviewed_at?`, `status` (default `UPLOADED`), `status_description?`, `version_number` | Check `ck_kyc_document_owner`: exactly one of `person_id`/`organisation_id` is set (XOR) — this is `owner_type` in the API, derived, never stored as its own column. Unique `file_url` — the object-storage key, not the file bytes |
| `kyc_check` | `id`, `kyc_document_id?`, `person_id?`, `organisation_id?`, `check_type?`, `provider`, `result`, `note?` | The manual patch adds `note` and makes `check_type` nullable. The subject columns identify the check's owner. |
| `audit_log` | `id`, `user_account_id?`, `api_client_id?`, `product_id?`, `organisation_id?`, `channel?`, `action`, `entity_type?`, `entity_id?`, `old_values` (json), `new_values` (json), `ip_address?`, `user_agent?`, `created_at` | One row per successful write, same transaction. `action` values are the spec's event names (`MERCHANT_CREATED`, `KYB_APPROVED`, …). `created_by`/`kyb_decided_by`/`first_user_created_by` in API responses are **read back from this table**, not stored columns — write the row before the response is built |

## Access and roles (shared platform tables, not onboarding-specific)

| Table | Key columns | Notes |
|---|---|---|
| `permission` | `id`, `code` (unique), `name`, `description` | `psp.*` codes (`backoffice.merchant.view`, `backoffice.kyb.approve`, …) |
| `role` | `id`, `code` (unique), `name`, `description` | Platform roles; `role_permission` joins to `permission` |
| `role_assignment` | `id`, `role_id`, `user_account_id?`, `api_client_id?`, `organisation_id?` | The manual SQL Server patch adds `organisation_id` for merchant-scoped grants. |
| `user_account` | `id`, `user_type`, `person_id`, `username?`, `password_hash?`, `pin_hash?`, `password_change_required`, `mfa_enabled`, `mfa_secret?`, `status` (default `PENDING`) | Unique `(user_type, person_id)`, unique `username` |
| `customer_profile` | `user_account_id` (PK/FK), `registered_at` | Marks a shared customer identity on a new or existing account; product-specific KYC is separate. |
| `customer_email_verification` | `user_account_id` (unique), `token_hash`, `expires_at`, `consumed_at?`, `last_issued_at?`, `version_number` | One current code per pending customer; resend replaces the hash. |
| `organisation_user` | `id`, `organisation_id`, `user_account_id`, `job_title?`, `status` | Merchant user creation sets this link, and the new `user_account`, to `ACTIVE` immediately; the account's `password_change_required` starts `true`. |
| `api_client` | `id`, `client_type`, `organisation_id?`, `name`, `environment` (default `LIVE`), `client_key` (unique, public; `client_id` before `database/identity_client_key_rename.sql`), `client_secret_hash?`, `access_token_ttl_seconds` (default `3600`), `status` (default `ACTIVE`) | The manual SQL Server patch removes the legacy `allowed_ips` and `client_key_hash` columns (the gateway owns IP allowlists; a client was never looked up by a hash of its key). The patch also adds `previous_secret_hash`, `previous_secret_expires_at`, and `last_used_at`. |

## Reference tables

| Table | Key columns | Notes |
|---|---|---|
| `country` | `id`, `country_code` (char 2, unique), `alpha3_code`, `numeric_code`, `name`, `currency_id` → `currency.id`, `dial_code`, `national_number_length` | API's `country_code` fields are this table's `country_code`; FKs everywhere else use the numeric `id`, so a lookup-by-code join is needed at every boundary |
| `currency` | `id`, `currency_code` (char 3, unique), `numeric_code`, `name`, `minor_units`, `is_enabled` | |
| `product` | `id`, `code` (unique), `name`, `legal_entity_name?`, `status` (default `ACTIVE`) | The manual patch seeds `psp`, `PSP_COLLECTION` and `PSP_PAYOUT` when absent. |
| `identity_outbox_event` | `event_id`, `event_type`, `payload`, `created_at`, `published_at?`, `attempt_count`, `next_attempt_at?`, `last_error?` | Manual-patch table used for `communication.requested`; broker publishing starts after the business transaction commits. |

## Not in `identity.sql` at all

The collection and payout setup routes (ONB-07, ONB-08: services, paybills, fee plans, settlement
accounts, webhook config) read/write tables that **belong to the collection and payout services**,
not to this schema. Nothing under "Setup and access" in the spec has a table here. Treat every such
route as calling out to another service (directly, or via the outbox) — never invent a local table
for it.

## Current schema operations

Apply `database/identity_mssql_patch.sql` before deploying changes that use the patched columns
or tables. It adds merchant-scoped role assignments, API-client rotation fields, the check note,
product seed rows, customer profiles and verification, version columns for concurrent writes, and
the identity outbox. It also removes `api_client.allowed_ips`, which is owned by the gateway, and
drops `merchant_account_invitation` (ONB-09 no longer uses a redeemed setup code). Flyway remains
disabled;
the old MySQL migrations are archival. Lockout state is held in Redis.

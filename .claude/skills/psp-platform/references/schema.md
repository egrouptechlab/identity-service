# Identity schema cheat sheet

Source of truth: `docs/sql/identity.sql`. Column and enum names here are copied verbatim — use
these names in entities, DTOs and queries, never a paraphrase. All timestamps are `datetime` (UTC);
all soft deletes are `is_deleted tinyint(1)`, never a hard delete.

## Core onboarding tables

| Table | Key columns | Notes |
|---|---|---|
| `organisation` | `id`, `legal_name`, `trading_name`, `organisation_type`, `registration_number`, `tax_number`, `email`, `phone_number`, `website`, `country_id` → `country.id`, `status` (default `PENDING`), `status_description` | Unique `(country_id, registration_number)` (`uq_organisation_registration`). The spec's `status` enum is `ACTIVE`, `SUSPENDED`, `CLOSED`; the column default `PENDING` is the DDL's default only — the spec never puts a merchant in `PENDING` organisation status, so treat a row you create as `ACTIVE`-bound once capture completes (see Open question below) |
| `organisation_product` | `id`, `organisation_id`, `product_id` → `product.id`, `product_role`, `status` (default `PENDING`), `status_description` | Unique `(organisation_id, product_id)`. **This one table carries three different meanings** depending on which `product` row it points at: KYB (`product.code = 'psp'`, `product_role = 'MERCHANT'`, status `PENDING`/`ACTIVE`/`REJECTED`) and each feature (`product.code = 'PSP_COLLECTION'` or `'PSP_PAYOUT'`, status `ACTIVE`/`SUSPENDED`). `product` itself has no seed rows in `identity.sql` — the `psp`, `PSP_COLLECTION`, `PSP_PAYOUT` rows must exist (Flyway seed or an open question, see below) |
| `organisation_address` | `id`, `organisation_id`, `address_type`, `address_line1`, `address_line2?`, `city`, `region?`, `postal_code?`, `country_id` | Unique `(organisation_id, address_type)` — this is *how* "one per address_type" is enforced; a second POST of the same type is an upsert (delete+insert or update), never a second row |
| `organisation_person` | `id`, `organisation_id`, `person_id`, `relationship`, `position_title?` | Unique `(organisation_id, person_id, relationship)`. The link; removing it (`DELETE .../people/:linkId`) deletes this row, never `person` |
| `person` | `id`, `first_name`, `middle_name?`, `last_name`, `date_of_birth?`, `gender?`, `id_type?`, `id_number?`, `id_country_code?`, `id_country_id?` → `country.id`, `phone_number?`, `email?` | Unique `email`, unique `phone_number`, unique `(id_country_code, id_type, id_number)`. **These three uniques are how "a person known by ID, phone or email is reused" (ONB-03) is implemented**: look up by whichever of the three fields is present before inserting |
| `kyc_document` | `id`, `person_id?`, `organisation_id?`, `document_type`, `document_number?`, `file_url`, `mime_type`, `file_size_bytes`, `reviewed_at?`, `status` (default `UPLOADED`), `status_description?` | Check `ck_kyc_document_owner`: exactly one of `person_id`/`organisation_id` is set (XOR) — this is `owner_type` in the API, derived, never stored as its own column. Unique `file_url` — the object-storage key, not the file bytes |
| `kyc_check` | `id`, `kyc_document_id?`, `person_id?`, `organisation_id?`, `check_type`, `provider`, `result` | Check `ck_kyc_check_subject`: exactly one of the three subject columns is set — this is `subject_type`/`subject_id` in the API. `provider = 'MANUAL'` for a manually recorded check; no separate `note` column exists (see Open question) |
| `audit_log` | `id`, `user_account_id?`, `api_client_id?`, `product_id?`, `organisation_id?`, `channel?`, `action`, `entity_type?`, `entity_id?`, `old_values` (json), `new_values` (json), `ip_address?`, `user_agent?`, `created_at` | One row per successful write, same transaction. `action` values are the spec's event names (`MERCHANT_CREATED`, `KYB_APPROVED`, …). `created_by`/`kyb_decided_by`/`invited_by` in API responses are **read back from this table**, not stored columns — write the row before the response is built |

## Access and roles (shared platform tables, not onboarding-specific)

| Table | Key columns | Notes |
|---|---|---|
| `permission` | `id`, `code` (unique), `name`, `description` | `psp.*` codes (`psp.merchant.view`, `psp.kyb.approve`, …) |
| `role` | `id`, `code` (unique), `name`, `description` | Platform roles; `role_permission` joins to `permission` |
| `role_assignment` | `id`, `role_id`, `user_account_id?`, `api_client_id?` | **Missing `organisation_id`.** The spec (2026-11-12) decides merchant roles are per merchant via `role_assignment.organisation_id` — that column does not exist in `identity.sql` yet. A migration is required before ONB-09/ONB-10 roles can be implemented as specified |
| `user_account` | `id`, `user_type`, `person_id`, `username?`, `password_hash?`, `pin_hash?`, `password_change_required`, `mfa_enabled`, `mfa_secret?`, `status` (default `PENDING`) | Unique `(user_type, person_id)`, unique `username` |
| `customer_profile` | `user_account_id` (PK/FK), `registered_at` | Marks a shared customer identity on a new or existing account; product-specific KYC is separate. |
| `customer_email_verification` | `user_account_id` (unique), `token_hash`, `expires_at`, `consumed_at?`, `last_issued_at?` | One current code per pending customer; resend replaces the hash. |
| `merchant_account_invitation` | `user_account_id` (unique), `token_hash`, `expires_at`, `consumed_at?`, `last_issued_at?` | One current setup code per pending merchant account. |
| `identity_outbox_event` | `event_id` (unique), `event_type`, `payload`, publish/retry timestamps and counts | Transactional `communication.requested` delivery, using Collection's event envelope. |
| `organisation_user` | `id`, `organisation_id`, `user_account_id`, `job_title?`, `status` (default `INVITED`) | Unique `(organisation_id, user_account_id)` — a merchant user's link to one merchant |
| `api_client` | `id`, `client_type`, `organisation_id?`, `name`, `environment` (default `LIVE`), `client_id` (unique), `client_secret_hash?`, `client_key_hash?`, `access_token_ttl_seconds` (default `3600`), `status` (default `ACTIVE`) | The manual SQL Server patch removes the legacy `allowed_ips` column; the gateway owns IP allowlists. The patch also adds `previous_secret_hash`, `previous_secret_expires_at`, and `last_used_at`. |

## Reference tables

| Table | Key columns | Notes |
|---|---|---|
| `country` | `id`, `country_code` (char 2, unique), `alpha3_code`, `numeric_code`, `name`, `currency_id` → `currency.id`, `dial_code`, `national_number_length` | API's `country_code` fields are this table's `country_code`; FKs everywhere else use the numeric `id`, so a lookup-by-code join is needed at every boundary |
| `currency` | `id`, `currency_code` (char 3, unique), `numeric_code`, `name`, `minor_units`, `is_enabled` | |
| `product` | `id`, `code` (unique), `name`, `legal_entity_name?`, `status` (default `ACTIVE`) | No seed rows in `identity.sql`; `psp`/`PSP_COLLECTION`/`PSP_PAYOUT` must exist before any `organisation_product` row can be created |
| `outbox_event` | `id`, `event_type`, `entity_type`, `entity_id`, `payload` (json), `published_at?`, `status` (default `PENDING`) | Transactional outbox; use this, not a direct call, if a write needs to notify the collection/payout services of a new/synced merchant |

## Not in `identity.sql` at all

The collection and payout setup routes (ONB-07, ONB-08: services, paybills, fee plans, settlement
accounts, webhook config) read/write tables that **belong to the collection and payout services**,
not to this schema. Nothing under "Setup and access" in the spec has a table here. Treat every such
route as calling out to another service (directly, or via the outbox) — never invent a local table
for it.

## Open questions (carried from the spec; do not resolve by guessing)

1. **`role_assignment.organisation_id`** and **`api_client.previous_secret_hash` /
   `previous_secret_expires_at` / `last_used_at`** don't exist in `identity.sql` yet, but the
   migrations adding them are written and confirmed (module brief `00-foundation` part 7):
   `db/migration/V4__role_assignment_organisation.sql` and
   `V5__api_client_secret_rotation.sql`. **Not yet applied** — Flyway stays `enabled: false`
   (confirmed 2026-11-19: stays manual until the database is actually converted to MSSQL, same
   decision as part 1's driver swap). Don't code against these columns in ONB-09/10 until they're
   actually applied to the database you're running against.
2. **`kyc_check` has no `note` column.** The spec's `POST /merchants/:id/checks` body has an
   optional `note` (3–255) for `MANUAL` checks. Either it needs a migration too, or it's meant to go
   in `audit_log.new_values` — ask; don't assume.
3. **Lockout storage.** No `failed_login_attempts`/`locked_until` column on `user_account` — the
   spec assumes Redis holds it (open question 1 in the spec). Confirm before implementing
   `/users/:userId/unlock`.
4. **`product` seed rows** (`psp`, `PSP_COLLECTION`, `PSP_PAYOUT`) aren't in `identity.sql`. Confirm
   whether they're seeded by a migration in this repo or provisioned elsewhere before relying on
   them existing.

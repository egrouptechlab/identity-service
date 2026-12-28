# ONB-01…10 validation and business-rule checklist

Historical onboarding checklist. The original detailed spec was removed; verify each item against
the current controller, service and `docs/onboarding-delivery-status.md` before using it as a test
requirement. Collection and Payout setup belong to their own services.

## Conventions (every route)

- [ ] Unknown body key → 422 `UNKNOWN_FIELD` (`fail-on-unknown-properties`), including read-only/display fields
- [ ] No `Idempotency-Key` and no `updated_at` in requests (decided 2026-11-24); a client that still sends `updated_at` gets 422 `UNKNOWN_FIELD`
- [ ] Money fields are decimal strings of whole units in and out; `"12,500"`, `"12500.50"`, `"1e3"` → 422
- [ ] Response never carries `*_hash`, `*_enc`, a secret, or a raw phone/account number
- [ ] Lists have one fixed order ending in `id`; there is no `sort` parameter
- [ ] `totals` in a paged list is a separate query over the whole filtered set, never summed from one page
- [ ] `from`/`to` are UTC instants, `from` inclusive, `to` exclusive
- [ ] An audited merchant write inserts an `audit_log` row in the same transaction; a failed call writes none
- [ ] `@PreAuthorize` matches the Notes-column permission exactly (never a broader or narrower code)

## ONB-03 capture

- [ ] `(country_code, registration_number)` unique → 422 `DUPLICATE` with `data.id` of the existing merchant
- [ ] Email stored lower-case; phone stored as E.164 digits; ID number stored upper-case, no spaces
- [ ] At most one address per `address_type`; at least one person
- [ ] A person matched by ID, phone or email (in that order) is reused, not duplicated
- [ ] Creates `organisation`, a `psp`/`MERCHANT` `organisation_product` row at `PENDING`, and writes `MERCHANT_CREATED`

## ONB-04 documents and checks

- [ ] A document's owner is exactly one of organisation or a person linked to this merchant (`ck_kyc_document_owner`)
- [ ] File type is PDF/JPEG/PNG, ≤ 10 MB; bytes go to object storage, never the database; the DB keeps only the key
- [ ] Review requires current status `UPLOADED`; a rejection requires a 3–255 char reason
- [ ] A check names exactly one subject (`ck_kyc_check_subject`); `RUN` calls the provider and stores its result; `MANUAL` requires both `result` and `note`, stores `provider = 'MANUAL'`

## ONB-05 KYB decision

- [ ] Only while KYB status is `PENDING`
- [ ] The caller who wrote `MERCHANT_CREATED` for this merchant gets 403 `KYB_MAKER_CHECKER`, even holding `backoffice.kyb.approve`
- [ ] Approval blocked (422 `KYB_BLOCKED`, every blocker listed) while any document is `UPLOADED` or any subject's latest check is `FAIL`/`REVIEW`/`ERROR`
- [ ] A rejection requires a reason
- [ ] Approval sets KYB **and** `organisation.status` to `ACTIVE` in the same transaction

## ONB-06 features

- [ ] Refused (422 `FEATURE_NOT_ALLOWED`) unless KYB is `ACTIVE` **and** `organisation.status` is `ACTIVE`
- [ ] `SUSPEND`/`REACTIVATE` require a reason
- [ ] A newly enabled feature is `synced: false` until its owning service sets `identity_synced_at`

## ONB-07/08 setup (collection, payout — once a feature is synced)

- [ ] Every setup `GET` returns `{ "synced": false }` until the feature is `ACTIVE` and synced; a write before then → 422 `SERVICE_NOT_SYNCED`
- [ ] Copied identity fields (`trading_name`, `country_code`, `identity_status`) are read-only; sending one → 422 `UNKNOWN_FIELD`
- [ ] Collection: `merchant_code` matches `^[A-Z][A-Z0-9]{2,7}$`, globally unique; `industry_mcc` is 4 digits; webhook URL starts `https://`; at most one `ACTIVE` default service; `1 ≤ min_amount ≤ max_amount`; fee-plan windows on a service don't overlap (422 `FEE_PLAN_OVERLAP`) and match the service currency
- [ ] Payout: `per_payout_limit > 0`; `daily_limit ≥ per_payout_limit`; `approval_threshold` whole or null; only a `VERIFIED` beneficiary can be designated (422 `NOT_VERIFIED`); one `ACTIVE` settlement account per country; same destination twice → 422 `DUPLICATE`; enabling payouts needs `identity_status = ACTIVE` (422 `MERCHANT_NOT_ACTIVE`); disabling needs a reason

## ONB-09 merchant users

- [ ] Roles must be merchant roles (`MERCHANT_VIEWER`/`MAKER`/`CHECKER`/`ADMIN`), at least one; a staff role → 422 `MERCHANT_ROLE_ONLY`
- [ ] Merchant users reuse a person by email; a conflicting phone match is rejected
- [ ] Adding a user already linked to this merchant → 422 `DUPLICATE`
- [ ] A new merchant user is `ACTIVE` immediately, with a generated password (bcrypt-hashed) delivered by SMS if a phone number is on file, else email; `password_change_required` starts `true`
- [ ] Suspend/remove act on this merchant's link and role assignments **only** — never another merchant's link for the same person
- [ ] Suspend requires a reason
- [ ] `owner` is derived: `true` iff the person is linked as `BENEFICIAL_OWNER`
- [ ] **Blocked pending migration** (`references/schema.md` → open questions): roles are per merchant via `role_assignment.organisation_id`, which does not exist yet — raise before implementing, don't improvise a workaround table

## ONB-10 API keys

- [ ] Secret generated by identity, returned once, stored as a **bcrypt** hash (decided 2026-11-18, overriding the spec's "argon2id" wording — bcrypt is this platform's hash for every secret/password, API clients included) — never logged, never re-returned
- [ ] `client_secret` appears only in the create and rotate responses, never in a list or another read
- [ ] Rotation keeps the old secret valid 24 h via `previous_secret_expires_at`
- [ ] `environment = LIVE` only while the merchant has an `ACTIVE` feature (422 `LIVE_NOT_ALLOWED`)
- [ ] A `REVOKED` client can't be edited, rotated or reactivated
- [ ] Suspend/revoke require a reason
- [ ] **Blocked pending migration** (`references/schema.md` → open questions): `previous_secret_hash`, `previous_secret_expires_at`, `last_used_at` don't exist on `api_client` yet — raise before implementing

## Permissions and separation of duties (cross-cutting)

- [ ] `backoffice.merchant.view` gates every onboarding `GET`
- [ ] `backoffice.merchant.edit` gates capture, edit, documents, users, API keys, collection/payout setup
- [ ] `backoffice.kyb.review` gates document review and checks; `backoffice.kyb.approve` gates the KYB decision
- [ ] `backoffice.feature.manage` gates feature enable/suspend/reactivate
- [ ] `backoffice.fee.manage` (collection) / `backoffice.payout.fee_manage` / `backoffice.payout.enable` gate their routes exactly

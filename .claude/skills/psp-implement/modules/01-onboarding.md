# Module brief 01: onboarding (ONB-01 … ONB-10)

Sources: `docs/Merchant Onboarding API — Backend Spec.md` in full; `docs/sql/identity.sql`;
`references/schema.md`, `references/sql-templates.md`, `references/onboarding-checklist.md`.

**Prerequisite:** brief `00-foundation` (complete: envelope, errors, audit, auth, access control).

## Status

- **ONB-01 read routes are built: `GET /merchants`, `/merchants/board`, and
  `/merchants/options`.** `com.stride.identity.merchant`, with `Organisation`/`OrganisationProduct`
  in `platform/organisation` and `Country`/`Product` in `platform/reference`;
  `MerchantStatusCalculator` (pure, well-tested `stage`/`effective_status` derivation),
  `OrganisationSpecifications` (dynamic filters), `MerchantListService`, `MerchantOptionsService`, `MerchantController`.
  Covered by `MerchantStatusCalculatorTest`, `MerchantListServiceTest` (mocked repositories), and
  `MerchantOptionsServiceTest` (contract field names);
  the Criteria-API filter/Specification layer itself is **not independently tested** and
  **unverified against a real database** — no MSSQL instance exists yet to run against (same
  limitation as every foundation part).
  **Two gaps the spec doesn't resolve, decided here rather than invented:** `merchant_code` is
  always `null` (it's set via `PATCH /merchants/:id/collection`, data ONB-07 hasn't connected to
  yet); `stage`/`effective_status`/the `stage` filter treat "a feature live in its own service" as
  always `false` (unknowable until ONB-07/08 call out to collection/payout) — every non-`PENDING`
  merchant currently reads and filters as `CONFIGURING`, never `LIVE`, consistently across the row,
  the filter and the totals.
  `/merchants/**` and `/identity/**` each have their own stateless `SecurityFilterChain`;
  `HeaderAuthFilter` is built by a `@Bean` method in `SecurityConfig` rather than being a
  `@Component`, so `@WebMvcTest` slices don't pick it up.
  Permission enforcement is live: `RoleAssignmentAuthorityResolver` resolves each caller's
  permission codes from `role_assignment`, and the flows were verified end to end on 2026-11-24.
  No real end-to-end HTTP check was possible for the same reason, on top of there being no live
  database to run against.

## Build order

Follow the spec's own grouping; each step is independently shippable and testable.

1. **ONB-01 list and board — read routes built, see Status above.** `GET /merchants`, `GET
   /merchants/board`, `GET /merchants/options`.
   Server-paged, server-filtered (`stage`, `kyb_status`, `country_code`, `from`/`to`, `search`);
   `stage` is computed per merchant from the three queries in `references/sql-templates.md` — never
   stored, never filtered on with a stored column. `totals` is a separate count query per stage,
   never summed from a page.
2. **ONB-02 profile** — `GET /merchants/:id`: every row field plus addresses, people, features,
   documents, checks, and the derived fields (`references/domain.md`).
3. **ONB-03 capture** — `POST /merchants`: organisation + addresses (one per type) + people (≥1).
   Duplicate `(country_code, registration_number)` → 422 `DUPLICATE` with the existing id. Person
   reuse by ID/phone/email, in that order (`references/sql-templates.md`). Normalise email
   (lower-case), phone (E.164 digits), ID number (upper-case, no spaces) before storing. Creates
   the `psp`/`MERCHANT` `organisation_product` row at `PENDING` and writes `MERCHANT_CREATED`.
4. **ONB-04 documents and checks** — upload (object storage for bytes, the DB keeps only
   `file_url`; PDF/JPEG/PNG, ≤10 MB), review (needs `UPLOADED`, a rejection needs a 3–255 char
   reason), checks (`RUN` calls a provider — name and timeout are an open question in the spec;
   `MANUAL` requires `result` and `note`, where `note` needs either a migration or a different
   home — see `references/schema.md` → Open question 2).
5. **ONB-05 KYB decision** — `POST /merchants/:id/kyb`: only while `PENDING`; maker-checker via the
   `MERCHANT_CREATED` audit row (`references/sql-templates.md`); blocked (422 `KYB_BLOCKED`, every
   blocker listed) while any document is `UPLOADED` or any subject's latest check isn't `PASS`;
   approval sets KYB and `organisation.status` to `ACTIVE` together.
6. **ONB-06 features** — `POST /merchants/:id/features`: refused (422 `FEATURE_NOT_ALLOWED`)
   unless KYB and organisation are both `ACTIVE`; `SUSPEND`/`REACTIVATE` need a reason; a new
   feature is `synced: false` until the owning service sets `identity_synced_at` (confirm with that
   service's team how this signal arrives — event, poll or callback is an open question in the
   spec).
7. **ONB-07 collection setup** — Collection's own dashboard calls Collection directly; no
   onboarding proxy routes. Collection gates writes on sync. `merchant_code`
   `^[A-Z][A-Z0-9]{2,7}$` unique; `industry_mcc` 4 digits; webhook `https://`; `1 ≤ min_amount ≤
   max_amount`; fee-plan windows non-overlapping and currency-matched. Implement services, paybills
   and fee plans in Collection's own configuration API.
8. **ONB-08 payout setup** — Payout's own dashboard calls Payout directly; no onboarding proxy
   routes. Payout gates writes on sync. Limits whole numbers (`per_payout_limit > 0`,
   `daily_limit ≥ per_payout_limit`); settlement account designation needs `VERIFIED`; one `ACTIVE`
   per country; `payouts_enabled` needs `identity_status = ACTIVE`. Same caveat: most of this data
   belongs to the payout service.
9. **ONB-09 merchant users** — create active merchant accounts with email as username and a
   generated initial password delivered by email or SMS; require password change at first login.
   Reuse people as above; merchant roles only
   (`MERCHANT_VIEWER`/`MAKER`/`CHECKER`/`ADMIN`), `owner` derived from `BENEFICIAL_OWNER` linkage.
   **Blocked on a migration**: `role_assignment.organisation_id` doesn't exist yet
   (`references/schema.md`) — write and confirm it before this step, don't scope roles globally as
   a workaround.
10. **ONB-10 API keys** — secret generated once, **bcrypt**-hashed (not the spec's "argon2id" —
    decided 2026-11-18), returned once; rotation keeps the
    old secret valid 24 h; `LIVE` only with an `ACTIVE` feature. **Blocked on a migration**:
    `previous_secret_hash`, `previous_secret_expires_at`, `last_used_at` don't exist on
    `api_client` yet — same as above.

## Done when

Every row of `references/onboarding-checklist.md` has a test at the layer that enforces it, the
spec document matches what the code actually returns (field names, statuses, error codes), both
pending migrations are written and confirmed before the steps that need them, and the gate is
green.

## Raise these; don't decide them alone

The check-provider names and timeouts (spec open question 2); the object-storage bucket/key layout
and signed-link lifetime (open question 3); how `identity_synced_at` is learned (open question 4);
whether to add back any of the dropped fields (risk rating, check types, sanctions rule, document
hash/expiry, ownership percentage — spec open question 5 says ask before any of them return); the
two schema migrations above.

# The PSP platform, and where this service sits

A map, not a replacement: `docs/Merchant Onboarding API — Backend Spec.md` holds every rule for
this service's own routes.

## Services

| Service | Database | This repo's relationship |
|---|---|---|
| **identity** (this repo) | `identity` (`docs/sql/identity.sql`) | Owns organisations (merchants), people, KYB/KYC documents and checks, user accounts, API clients, roles, the audit log. This repo **is** the Portal BFF for onboarding — it serves `/merchants/*` directly, not through another BFF. It is also the platform's **Central Authentication service** (decided 2026-11-18): every user (staff, merchant users) and every API client authenticates here, not just against this repo's own routes |
| collection | `psp_collection` | Separate service/repo. Owns merchant services, fee plans, paybill links, payment requests. This repo's ONB-07 routes call out to it (or read from it once synced); its schema is not in this repo. It is also now a **caller of this repo's auth** — it trusts tokens/credentials this service issues or validates, direction reversed from the onboarding-only view |
| payout | `psp_payout` | Separate service/repo. Owns limits, approvals, fee plans, settlement accounts. ONB-08 routes call out to it; its schema is not in this repo. Also a **caller of this repo's auth**, same as collection |
| ledger | `psp_ledger` | Separate service/repo. Not touched by any ONB-01…10 route |
| portal (frontend) | — | The Next.js back-office app. It calls this service's routes directly for onboarding (per the spec's opening line) and never sees the database |

A merchant is `identity.organisation.id`; the collection and payout services reference the same
value as their own `organisation_id`/`merchant_id` — there is no cross-database join inside this
repo, only through whatever call or outbox event reaches those services.

## Roles and permission codes (spec → *Permissions and audit*)

| Code | Allows | Held by |
|---|---|---|
| `psp.merchant.view` | Every onboarding `GET` | Onboarding officer and approver, collections supervisor, payout approver, auditor |
| `psp.merchant.edit` | Capture, edit, documents, users, API keys, collection and payout setup | Onboarding officer and approver |
| `psp.kyb.review` | Document review, checks | Onboarding officer and approver |
| `psp.kyb.approve` | KYB decision | Onboarding approver |
| `psp.feature.manage` | Enable, suspend, reactivate features | Onboarding approver |
| `psp.fee.manage` | Collection fee plan windows | Collections supervisor |
| `psp.payout.fee_manage` | Payout fee plan windows | Payout approver |
| `psp.payout.enable` | Payouts on/off | Payout approver |

These codes are platform-wide rows in `permission`/`role`/`role_permission` (`identity.sql`); which
*role* holds which code is a platform decision, not this service's to make — if an issue implies
moving a code between roles, raise it rather than deciding it.

## Status vocabularies

| Thing | Values |
|---|---|
| `organisation.status` | `ACTIVE`, `SUSPENDED`, `CLOSED` |
| KYB (`organisation_product`, product `psp`) | `PENDING`, `ACTIVE`, `REJECTED` |
| Feature (`organisation_product`, `PSP_COLLECTION`/`PSP_PAYOUT`) | `ACTIVE`, `SUSPENDED` |
| `kyc_document.status` | `UPLOADED`, `ACCEPTED`, `REJECTED` |
| `kyc_check.result` | `PASS`, `FAIL`, `REVIEW`, `ERROR` |
| `organisation_user.status` | `INVITED`, `ACTIVE`, `SUSPENDED` (and whatever the user-removal flow uses — confirm against `is_deleted` vs. a status value before coding the removal route) |
| `api_client.status` | `ACTIVE`, `SUSPENDED`, `REVOKED` |

These are stored as `VARCHAR`, not SQL `ENUM` (`identity.sql`) — the application layer is the only
place these sets are enforced; validate against the spec's exact list, not against the column type.

## Derived fields (computed on read, never stored, never accepted in a request body)

| Field | Rule |
|---|---|
| `kyb_status`, `kyb_status_description` | From the merchant's `psp`/`MERCHANT` `organisation_product` row |
| `stage` | `CAPTURED` (KYB `PENDING`, no documents) → `KYB_IN_REVIEW` (KYB `PENDING`, ≥1 document) → `CONFIGURING` (a feature exists, none live) → `LIVE` (≥1 feature live in its service) |
| `effective_status` | `CLOSED` if deleted; else organisation status if not `ACTIVE`; else `KYB_PENDING` if KYB isn't `ACTIVE`; else `SUSPENDED` if every feature is suspended; else `ACTIVE` |
| `created_by`, `kyb_decided_by`, `invited_by` | Actor + time, read back from the matching `audit_log` row (`MERCHANT_CREATED`, latest `KYB_APPROVED`/`KYB_REJECTED`, `MERCHANT_USER_INVITED`) |
| `features[].synced` | `true` once the feature's owning service has set `identity_synced_at` |
| `document_count` | Non-deleted documents |

## Audit event catalogue (spec → *Audit events*; write the exact string)

| Action | Written by |
|---|---|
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

# Onboarding delivery status

The API contract is `Merchant Onboarding API — Backend Spec.md`; the implementation order is
`.claude/skills/psp-implement/modules/01-onboarding.md`. This note records integration facts
found while implementing the onboarding routes on 2026-11-23.

| Area | Current state | Next work |
| --- | --- | --- |
| ONB-01 list, board, options | Routes and unit tests exist. Stage and merchant code still lack collection/payout signals. | Connect service read adapters; verify filters and JSON against a real database and the portal. |
| ONB-02 and ONB-03 | Profile, capture, update, address and person routes exist with audit and idempotency. | Verify persistence and JSON against MySQL and portal. |
| ONB-04 and ONB-05 | Document, check and KYB routes exist with local development storage/check adapters. | Verify maker-checker and file lifecycle against MySQL; configure production providers. |
| ONB-06 | Unavailable: current peer APIs cannot confirm sync or enforce suspension, and peer services are outside this change by user direction. | Implement the peer contracts as a separate change, then enable identity's feature route. |
| ONB-07 and ONB-08 | Setup is owned by Collection and Payout dashboards, with no onboarding proxy routes. | Peer setup CRUD and validation are separate service work, outside this change. |
| ONB-09 | Merchant user CRUD, role, status, lockout and password-change routes exist. Email is username; initial password goes to a local development outbox. | Verify with MySQL and configure a production email/SMS delivery adapter. |
| ONB-10 | API-client management routes exist and use the project's chosen bcrypt encoder for secrets. | Verify rotation with MySQL and complete credential exchange in the central auth module. |

## Integration decisions and gaps

- `/identity/auth/validate` now signs a 60-second RS256 grant JWT for an explicit Collection or
  Payout audience. The private key is supplied through `SIGNED_GRANTS_PRIVATE_KEY`; the peer
  public key and `require-signed-grants` settings must be configured at deployment. Peer services
  were not edited. The proxy must overwrite all `X-User-*` headers.

- Document storage and automated checks will start with local development adapters. Production
  storage/provider endpoints and credentials still need to be supplied before deployment.
- Collection and payout sync should be determined through service read endpoints once they exist.
  This change does not edit peer services or expose setup proxy routes. Their dashboards call the
  owning services directly.
- `docs/sql/identity.sql` and the app now target MySQL. Flyway remains disabled until the existing
  schema is baselined. V4/V5 add merchant-scoped roles and secret rotation; V6 adds manual-check
  notes; V7 seeds product codes; V8 makes check type optional; V9 seeds merchant roles; V10 seeds
  countries and currencies. Their application to a live
  database is not yet verified.
- The old MERL code is outside this onboarding slice. The foundation brief records the decision
  to keep that live system until cutover.

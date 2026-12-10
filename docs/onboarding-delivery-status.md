# Onboarding delivery status

The API contract is `Merchant Onboarding API — Backend Spec.md`; the implementation order is
`.claude/skills/psp-implement/modules/01-onboarding.md`. This note records integration facts
found while implementing the onboarding routes on 2026-11-23.

| Area | Current state | Next work |
| --- | --- | --- |
| ONB-01 list, board, options | Routes and unit tests exist. Stage and merchant code still lack collection/payout signals. | Connect service read adapters; verify filters and JSON against a real database and the portal. |
| ONB-02 and ONB-03 | Profile, capture, update, address and person routes exist with audit and idempotency. | Verify persistence and JSON against SQL Server and portal. |
| ONB-04 and ONB-05 | Document, check and KYB routes exist with local development storage/check adapters. | Verify maker-checker and file lifecycle against SQL Server; configure production providers. |
| ONB-06 | Unavailable: current peer APIs cannot confirm sync or enforce suspension, and peer services are outside this change by user direction. | Implement the peer contracts as a separate change, then enable identity's feature route. |
| ONB-07 and ONB-08 | Setup is owned by Collection and Payout dashboards, with no onboarding proxy routes. | Peer setup CRUD and validation are separate service work, outside this change. |
| ONB-09 | Merchant user CRUD, role, status, lockout and password-change routes exist. New users receive a one-time setup token through `communication.requested`; their account remains pending until they set a password. Merchant admins can resend an invitation after a five-minute cooldown. | Verify against SQL Server and Communication Service. |
| ONB-10 | API-client management and credential exchange routes exist. Tokens carry current merchant-scoped grants; rotation, suspension and revocation revoke existing tokens. The SQL Server patch drops the legacy API-client allowlist column. | Verify SQL Server, gateway-owned allowlists, and Collection/Payout behavior end to end, including principal attribution. |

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
- The app targets SQL Server. `database/identity_mssql_patch.sql` is the manual schema patch;
  the old MySQL migrations are archival. Schema compatibility and transactional behavior still
  need verification against a running SQL Server database.
- Shared customer registration is available at `/identity/customers/register` and `/identity/customers/verify`.
  Pending accounts can request a replacement code; signed-in merchant and ops users can attach a
  customer profile to their existing account through `/identity/customers/enroll`. Product enrollment
  and KYC remain product-owned and must be specified before customer access to a product is granted.
- Communication requests use the same `communication.requested` payload and RabbitMQ exchange as
  Collection. Identity stores an `identity_outbox_event` row in the business transaction and retries
  unconfirmed or unroutable messages. Configure the stage-specific broker and exchange before deployment.
- The legacy MERL code was removed on 2026-11-25; every class now lives under `com.stride.identity`.

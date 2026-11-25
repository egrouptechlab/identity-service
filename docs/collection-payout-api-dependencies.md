# Collection and payout ownership for ONB-06–08

Identity owns KYB and the intended feature state (ONB-06). No Collection or Payout code is changed
as part of this onboarding work. Their current APIs do not expose the sync and feature-state
contracts needed for a safe ONB-06 implementation: identity cannot prove that a feature is synced
or that a suspension prevents new transactions. ONB-06 remains unavailable until those contracts
are provided separately. The services never share their databases.

Collection and Payout own their setup CRUD (ONB-07/08). Their dashboards call their respective
services directly. Onboarding has no `/merchants/{id}/collection` or `/merchants/{id}/payout`
proxy routes. The setup validation, optimistic versions, idempotency, masking and audit live
with each service's own configuration API.

| Contract | Collection | Payout |
| --- | --- | --- |
| Read merchant by identity organisation ID | Needed, not currently exposed | Needed, not currently exposed |
| Apply and confirm feature state | Needed, not currently exposed | Needed, not currently exposed |
| Gate new transactions on feature state | Needed in Collection | Needed in Payout |
| Setup CRUD | Collection dashboard APIs | Payout dashboard APIs |

The existing peer controllers expose only part of the setup surface. ONB-07 needs
merchant settings, services, paybill links and fee-plan assignments. ONB-08 needs limits,
approvals, payout fee plans, settlement beneficiaries, name enquiry, designation and payouts
on/off. These belong in the owning repositories and are not forwarded through identity.

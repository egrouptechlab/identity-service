# Seed logins (local and test only)

Accounts created by `database/seed.sql`. **Never load that seed into production**: every account shares one
known password.

**Password for every account: `Stride#Local2026`**

The password is stored as a bcrypt hash (`$2a$10$…`, what Identity's `BCryptPasswordEncoder` checks), never
as plain text. No account has to change its password at first sign-in.

## Back-office users (user type `STAFF`)

Each role applies platform-wide.

| Username | Name | Role | What they can do |
|---|---|---|---|
| `super.admin` | Amina Otieno | `BACKOFFICE_SUPER_ADMIN` + `FINANCE_TEAM` | Everything, including reference-data delivery and Finance wallets |
| `super.admin2` | Brian Mutua | `BACKOFFICE_SUPER_ADMIN` + `FINANCE_TEAM` | Everything (a second admin, for maker-checker steps) |
| `ceo` | Grace Wambui | `BACKOFFICE_CEO` | Sees every area and the audit log; changes nothing |
| `coo` | Daniel Kiprono | `BACKOFFICE_COO` | Daily operations: suspense, webhooks, providers, routes, preparing payouts |
| `cbo` | Faith Achieng | `BACKOFFICE_CBO` | Merchants and KYB approval, features, fee plans, enabling payouts |
| `finance` | Peter Njoroge | `BACKOFFICE_FINANCE` + `FINANCE_TEAM` | Approves payouts and refunds, screening, adjustments, float, department wallets |
| `admin` | Mercy Chebet | `BACKOFFICE_ADMIN` | Users, roles and the audit log |
| `payouts` | Kevin Omondi | `BACKOFFICE_PAYOUT` | Prepares payouts and bulk files, beneficiaries, status queries |
| `collections` | Ruth Nyambura | `BACKOFFICE_COLLECTIONS` | Collection suspense and webhook resends |
| `onboarding` | James Mwangi | `BACKOFFICE_ONBOARDING` | Captures merchants and reviews KYB; can't approve |

## Merchant users (user type `MERCHANT`)

Each role applies to the named merchant only.

| Username | Name | Merchant | Role |
|---|---|---|---|
| `buysimu.admin` | Esther Kariuki | Buysimu | `MERCHANT_ADMIN` |
| `buysimu.maker` | John Maina | Buysimu | `MERCHANT_MAKER` |
| `buysimu.checker` | Irene Wairimu | Buysimu | `MERCHANT_CHECKER` |
| `buysimu.viewer` | Victor Odhiambo | Buysimu | `MERCHANT_VIEWER` |
| `test1.admin` | Samuel Kibet | Test1 | `MERCHANT_ADMIN` |
| `test2.admin` | Joseph Okello | Test2 | `MERCHANT_ADMIN` |
| `test5.admin` | Ann Jepkosgei | Test5 | `MERCHANT_ADMIN` |

## Merchants

| Merchant | Registration | Country | State |
|---|---|---|---|
| Buysimu | `PVT-SEED0001` | KE | KYB approved |
| Test1 | `PVT-SEED0002` | KE | KYB approved |
| Test2 | `UG-SEED0003` | UG | KYB approved |
| Test3 | `BN-SEED0004` | KE | Captured, KYB pending (no users) |
| Test4 | `BN-SEED0005` | KE | KYB rejected (no users) |
| Test5 | `PLC-SEED0006` | KE | KYB approved |

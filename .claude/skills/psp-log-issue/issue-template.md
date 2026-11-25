## Summary

<!-- Two sentences: who needs what from this backend, and why. -->

**Type:** feature | bug | change | migration | chore
**Spec features:** <!-- e.g. ONB-05, X-04 -->
**Requested by:** <!-- role, not name: "onboarding approver", "payout approver" -->

## Why

<!-- The problem today, in the requester's terms. For a bug: what the spec says (section) and what
the backend does instead, with steps to reproduce (`./gradlew bootRun`, the request that fails). -->

## Who uses it

<!-- Roles from the spec's permission table (psp-platform/references/domain.md), and the
permission code(s) involved. -->

## Acceptance criteria

- [ ] **Given** … **when** … **then** …
- [ ] **Given** … **when** … **then** …
<!-- Include who must NOT be able to do it (missing permission code, the merchant's own creator for
a KYB decision). -->

## Out of scope

-

## Where it lands (a first look, not a design)

- **Routes / tables:** <!-- e.g. POST /merchants/:id/kyb; organisation_product, audit_log -->
- **Permissions:** <!-- psp.* codes -->
- **Schema:** exists as-is / needs a migration (cite `references/schema.md` → Open questions)
- **Affected:** portal frontend: yes/no · collection/payout services: yes/no

## Money, data and access

<!-- Money fields touched, maker-checker, masked/secret data, a figure the portal reconciles.
"None found" only after checking. -->

## Open questions

<!-- Each with the assumption used if the requester said "use your judgement". -->

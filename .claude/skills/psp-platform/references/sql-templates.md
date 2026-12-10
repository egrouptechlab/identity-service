# Reusable queries for the onboarding domain

Parameterised SQL for the rules that recur across ONB-01…10. Use derived Spring Data methods for simple predicates and JPQL/Criteria for joins, grouping,
and cross-entity rules; keep the parameter names when porting a query. Every query excludes `is_deleted = 1`
rows (never add this at the entity level in a way that silently drops rows during a count/total
query, which must also exclude them).

## Stage derivation (ONB-01 list, ONB-02 profile)

Stage is **never stored**; compute it on every read. One merchant at a time (`:organisationId`),
or batched for a list page:

```sql
-- KYB status for the merchant (product 'psp', product_role 'MERCHANT')
SELECT op.status AS kyb_status, op.status_description AS kyb_status_description
FROM organisation_product op
JOIN product p ON p.id = op.product_id
WHERE op.organisation_id = :organisationId
  AND p.code = 'psp'
  AND op.product_role = 'MERCHANT'
  AND op.is_deleted = 0;

-- Document count, to tell CAPTURED from KYB_IN_REVIEW (PENDING KYB)
SELECT COUNT(*) FROM kyc_document
WHERE organisation_id = :organisationId AND is_deleted = 0;

-- Feature rows, to tell CONFIGURING from LIVE (any ACTIVE feature, synced)
SELECT p.code AS feature, op.status, op.status_description
FROM organisation_product op
JOIN product p ON p.id = op.product_id
WHERE op.organisation_id = :organisationId
  AND p.code IN ('PSP_COLLECTION', 'PSP_PAYOUT')
  AND op.is_deleted = 0;
```

`stage` and `effective_status` are then computed in the service layer from these three results per
the rules in `domain model` / `derived fields` (spec) — don't push the `CASE` logic into SQL; keep
it testable as a pure function over the three query results.

## Duplicate registration check (ONB-03 capture)

```sql
SELECT id FROM organisation
WHERE country_id = :countryId AND registration_number = :registrationNumber AND is_deleted = 0;
```

A hit → 422 `DUPLICATE` with `data: { "id": <id> }`. Run this inside the same transaction as the
insert (or rely on `uq_organisation_registration` and catch the constraint violation) — never
check-then-insert across two transactions.

## Person reuse (ONB-03 capture, ONB-09 invite)

Look up in this order — the first match wins, never merge multiple matches silently:

```sql
SELECT id FROM person WHERE id_country_code = :idCountryCode AND id_type = :idType AND id_number = :idNumber AND is_deleted = 0;
SELECT id FROM person WHERE phone_number = :phoneNumber AND is_deleted = 0;
SELECT id FROM person WHERE email = :email AND is_deleted = 0;
```

## KYB approval blockers (ONB-05)

Approval is refused (422 `KYB_BLOCKED`) while either query below returns rows; list every row as a
blocker in `errors[]`, don't just refuse on the first one found:

```sql
-- Any document not yet reviewed
SELECT id, document_type FROM kyc_document
WHERE organisation_id = :organisationId AND status = 'UPLOADED' AND is_deleted = 0;

-- Latest check per subject that is not PASS (one row per subject, by created_at desc)
SELECT subject_result.*
FROM (
    SELECT kc.*,
           ROW_NUMBER() OVER (
             PARTITION BY kc.organisation_id, kc.person_id, kc.kyc_document_id
             ORDER BY kc.created_at DESC
           ) AS rn
    FROM kyc_check kc
    WHERE kc.is_deleted = 0
      AND (kc.organisation_id = :organisationId
           OR kc.person_id IN (SELECT person_id FROM organisation_person WHERE organisation_id = :organisationId AND is_deleted = 0)
           OR kc.kyc_document_id IN (SELECT id FROM kyc_document WHERE organisation_id = :organisationId AND is_deleted = 0))
) subject_result
WHERE subject_result.rn = 1 AND subject_result.result <> 'PASS';
```

Separation-of-duties check (403 `KYB_MAKER_CHECKER`) — same transaction, before the blockers query:

```sql
SELECT user_account_id FROM audit_log
WHERE entity_type = 'organisation' AND entity_id = :organisationId AND action = 'MERCHANT_CREATED'
ORDER BY created_at ASC LIMIT 1;
```

If this equals the caller's `user_account_id`, refuse before running the blocker checks at all.

## Feature gating (ONB-06)

```sql
SELECT op.status FROM organisation_product op
JOIN product p ON p.id = op.product_id
WHERE op.organisation_id = :organisationId AND p.code = 'psp' AND op.product_role = 'MERCHANT'
  AND op.is_deleted = 0;
-- must be ACTIVE, and organisation.status must be ACTIVE, or 422 FEATURE_NOT_ALLOWED
```

## Paged list with totals (every `GET` list route)

Run the filtered count **once**, separately from the page, and never derive `totals` by summing a
page:

```sql
SELECT COUNT(*) FROM organisation o WHERE o.is_deleted = 0 /* + filters */;
SELECT * FROM organisation o WHERE o.is_deleted = 0 /* + filters */
ORDER BY :sortColumn :sortDirection LIMIT :pageSize OFFSET :offset;
```

`:sortColumn` must be validated against the route's allow-listed sort fields before interpolation —
**never build `ORDER BY` from an unvalidated client string**; bind it from an enum/switch, not raw
concatenation.

## Audit row (audited merchant write)

```sql
INSERT INTO audit_log (user_account_id, api_client_id, organisation_id, action, entity_type,
                        entity_id, old_values, new_values, created_at)
VALUES (:userAccountId, :apiClientId, :organisationId, :action, :entityType, :entityId,
        :oldValuesJson, :newValuesJson, :now);
```

Same transaction as the write it records. A rolled-back write must roll this back too (don't
write the audit row in a separate transaction/`@Async` fire-and-forget — the spec requires one row
per *successful* write, and a separate transaction can commit the audit row for a write that then
fails).

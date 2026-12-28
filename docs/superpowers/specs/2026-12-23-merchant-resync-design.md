# On-demand merchant resync to Collection, Payout and Finance

## Intent and why

Identity pushes every merchant to Collection, Payout and Finance over direct REST
(`MerchantSyncService`, `PaymentServiceClient`) after it's captured and again after KYB approval.
The push is fire-and-forget: a failed `PUT` is logged and never retried until the merchant is
next created/updated/decided on, and nothing about the attempt is visible anywhere a human can
see. The admin portal's merchant profile already shows whether a merchant has reached Collection
or Payout (`ServiceLinkTab`, live-querying each service's own merchant search), but when it hasn't,
the copy says *"Identity doesn't send merchants to the services yet; ask the platform team to
provision it"* — which is simply wrong now, and sends a support person chasing the wrong fix.

This gives back-office staff a way to force a merchant out to all three services on demand and see
exactly what each one said, the same way they already can for reference data (countries and
currencies, via `ReferenceDeliveryService`/`ReferenceDeliveryController`).

## Goals

- A permission-gated, audited route on identity that re-sends one merchant to Collection, Payout
  and Finance right now, synchronously, and returns each service's outcome in the response.
- The portal's merchant profile gets a "Resync" action and shows that outcome per service.
- Fix the stale "missing" copy in `ServiceLinkTab` to stop blaming a platform-team provisioning
  gap that doesn't exist.

## Non-goals / anti-goals

- No automatic retry, outbox, or queue for merchant sync. Already decided against; this doesn't
  reopen it.
- No persisted sync-attempt history. Identity keeps no delivery history beyond its audit log —
  the same rule `ReferenceDeliveryService` already follows, and for the same reason: a screen that
  claims an older state it can't vouch for is worse than one that says nothing. The screen only
  ever shows *this visit's* outcome.
- Not changing when the automatic push fires (still: merchant creation, merchant update of a
  synced field, KYB decision). Resync is an addition, not a replacement.
- Not adding a merchant-side setup screen for Finance in the portal. Finance's outcome is shown
  wherever the result is shown (it's one of the three targets every push already hits), but there
  is no "open Finance's merchant screen" link, because none exists today.

## Constraints

- Masked/secret data rules, permission-per-route, and audit-on-every-write all apply as usual.
- `MerchantSyncService` already owns this concern (`sendAfterCommit`, the three-way `put`); the new
  on-demand path reuses it rather than duplicating the three `PaymentServiceClient.put` calls.
- Follows the existing `ReferenceDeliveryService` pattern precisely, since it already solves the
  identical problem (on-demand, audited delivery with a same-request outcome, no persistence).

## Approaches considered

- **A — Resync button, no result detail.** Re-fire the push; let the portal's existing live
  cross-service search (`findServiceLink`) pick up the new state on refresh. Cheapest, but tells
  you nothing about *why* a merchant is still missing — you're retrying blind.
- **B — Persist last-attempt status per service in a new table.** Richer: shows failure reason even
  without clicking resync. Rejected: it's a new persistence model for something the codebase has
  already solved without one, and it reopens the "do we need durable delivery state" question that
  the no-queue decision already closed for this exact feature.
- **B′ — Chosen.** Mirror `ReferenceDeliveryService` exactly: synchronous on-demand delivery, audited
  before the network calls start, outcome returned in the response and shown for that visit only.
  No schema change, no new persistence, same mental model staff already have from Reference Data.

## Design

### Identity (`stride-identity-service`)

**`MerchantSyncService`** — extract the three-way dispatch so both the automatic
(`@TransactionalEventListener`) and the new on-demand path use it, and so the listener's log line
and the on-demand response are built from the same data:

```java
Map<String, String> dispatch(MerchantSyncRequest request) { ... } // the body of today's send(), minus logging
```

`send()` (the event listener) calls `dispatch` and logs as it does today.

`resync` must not be `@Transactional` itself: `AuditWriter.record` is `@Transactional` and only
opens its own transaction when the caller has none, so wrapping `resync` in a transaction would
delay the audit commit until after the network calls — breaking the "audit commits before any
network call starts" guarantee this whole design mirrors from `ReferenceDeliveryService`. But
`MerchantMapper.toSyncRequest` reads `merchant.getCountry()` and `country.getCurrency()`, both
`@ManyToOne(LAZY)`, and `open-in-view` is off — so the lookup needs its associations loaded without
relying on an open session. `CountryRepository` already solves exactly this for
`ReferenceDeliveryService`, with `findWithCurrencyByCountryCodeAndDeletedFalse`
(`@EntityGraph(attributePaths = "currency")`, commented "for use outside a transaction"). Add the
equivalent to `OrganisationRepository`:

```java
/** The merchant with its country and the country's currency loaded, for use outside a transaction. */
@EntityGraph(attributePaths = "country.currency")
Optional<Organisation> findWithCountryByIdAndDeletedFalse(Long id);
```

```java
public MerchantSyncResult resync(long merchantId, AccessSession actor) {
    Organisation merchant = organisationRepository.findWithCountryByIdAndDeletedFalse(merchantId)
            .orElseThrow(() -> new NotFoundException(MerchantLookup.MERCHANT_NOT_FOUND));
    MerchantSyncRequest request = merchantMapper.toSyncRequest(merchant);
    auditWriter.record(AuditEntry.performedBy(actor)
            .action(AuditAction.MERCHANT_SYNC_REQUESTED)
            .entityType(AuditEntityType.ORGANISATION)
            .entityId(merchantId)
            .newValues(Map.of("identityStatus", request.getIdentityStatus()))
            .build());
    return new MerchantSyncResult(merchantId, dispatch(request));
}
```

Now nothing in `resync` needs a transaction of its own: the fetch-joined lookup needs none, and
`AuditWriter` gets its own before any `dispatch` call reaches the network.

**New DTO**, mirroring `ReferenceDeliveryResult`:

```java
@Value
public class MerchantSyncResult {
    Long organisationId;
    Map<String, String> results; // "collection"/"payout"/"finance" -> outcome code
}
```

**`AuditAction`**: add `MERCHANT_SYNC_REQUESTED` (next to `REFERENCE_DELIVERY_REQUESTED`'s shape).
Catalogue comment on the enum requires it be added to `references/domain.md`'s audit event
catalogue first — do that as part of this change.

**`Permissions`**: add `MERCHANT_SYNC = "backoffice.merchant.sync"` / `CAN_SYNC_MERCHANT`, mirroring
`REFERENCE_SYNC`'s own dedicated permission rather than overloading `MERCHANT_EDIT` — resync isn't
editing the merchant, and a reviewer/approver without edit rights may still be the one troubleshooting
a sync gap.

**Role grants (decided, not left open):** `PSP_SUPER_ADMIN`, `PSP_CBO`, and `PSP_ONBOARDING` all
get `backoffice.merchant.sync` — the roles that already hold `backoffice.merchant.edit`/`backoffice.kyb.review`/
`backoffice.kyb.approve` today, i.e. everyone already trusted to act on a merchant's onboarding. Unlike
`REFERENCE_SYNC` (Super Admin only, in `database/seed.sql`/`prod_seed_mssql.sql`), this one starts
broader on purpose, since the people most likely to be staring at a stuck merchant are CBO/
Onboarding staff, not a Super Admin. Concretely:

- `database/seed.sql` and `database/prod_seed_mssql.sql`: add the permission row (next to the
  `REFERENCE_SYNC` row, ~line 88/103) and three grant rows — `PSP_SUPER_ADMIN`, `PSP_CBO`,
  `PSP_ONBOARDING` — next to their existing `backoffice.merchant.edit`/`psp.kyb.*` grants.
- Portal `src/lib/auth/catalog.ts`: add `P.merchantSync` to the `businessOps` array (`catalog.ts:79-87`)
  — that alone covers `PSP_CBO` and `PSP_SUPER_ADMIN`, since both spread `...businessOps` — and add
  it explicitly to `PSP_ONBOARDING`'s permission list (`catalog.ts:190`, currently
  `[...views, P.merchantEdit, P.kybReview]`), since that role doesn't use `businessOps`. Needed
  regardless of preference: `catalog.test.ts` asserts Super Admin holds every `psp.*` permission, so
  without this the suite fails, not just the product.

**`MerchantController`**: add

```java
@PostMapping("/{id}/resync")
@PreAuthorize(Permissions.CAN_SYNC_MERCHANT)
public ResponseEntity<ApiResponse<MerchantSyncResult>> resync(@PathVariable long id,
        @AuthenticationPrincipal AccessSession actor) {
    return ApiResponses.ok(merchantSyncService.resync(id, actor));
}
```

`MerchantController` already injects `MerchantSyncService`? No — check at build time; if not, add it
to the constructor like the other services there.

### Portal (`payments-admin-dashboard`)

**`src/lib/auth/catalog.ts`**: add `merchantSync: "backoffice.merchant.sync"` to `PERMISSIONS` and
`"backoffice.merchant.sync": "Resend a merchant to the services"` to the descriptions map.

**`src/features/merchants/api.ts`**: add a `resync(merchantId, idempotencyKey)` method, same shape
as `createReferenceApi.deliver` — `POST /merchants/:id/resync`, response
`{ organisation_id: number, results: Record<string,string> }`.

**`src/features/merchants/actions.ts`**: add `resyncMerchantAction`, same shape as
`deliverReferenceAction` (own `ActionResult & { result: MerchantSyncResult | null }` type, checks
`identityMode()` and the new permission, does not use the generic `send()` helper since that
discards the response body).

**`src/features/merchants/service-links.ts`** (or a new small `sync-model.ts` beside it): add

```ts
export interface MerchantSyncResult {
  organisationId: number;
  results: Partial<Record<DeliveryTarget, string>>;
}
```

reusing `DeliveryTarget`, `TARGET_NAMES`, and `outcomeLook` already exported from
`@/features/reference/model` — these are generic outcome-code formatting, not reference-specific,
so this imports them rather than duplicating them.

**UI placement** (my call): one call resyncs all three services at once, so the action and its
result don't belong inside a single service's tab. Add a "Resync" button next to the status badges
in `MerchantProfileView`'s header section (`merchant-profile.tsx`, near `effective`/`stage`
badges), visible when `identityMode && can.resync`. Below it, on click, show the three outcomes as
`StatusBadge`s (same `Outcome` rendering as `reference-data.tsx`), cleared on navigation — state
lives in `MerchantProfileView` next to `notice`, not inside `ServiceLinkTab`. `ServiceLinkTab`
itself is untouched except for its copy.

**`service-link-tab.tsx`**: replace the "missing" state's message. Today:

> "...hasn't been copied to {owner}, so its {service} setup can't start. Identity doesn't send
> merchants to the services yet; ask the platform team to provision it."

Becomes something like:

> "...hasn't been copied to {owner} yet. Identity sends new and updated merchants automatically;
> if this doesn't change after a moment, try Resync above, or ask the platform team if it still
> doesn't."

**`ProfileAccess`**: add `resync: boolean`, computed from `backoffice.merchant.sync` wherever the other
`can.*` flags are computed (`src/app/(portal)/onboarding/merchants/[id]/page.tsx`).

### Docs and other artefacts (ripple map)

- `references/domain.md`: add `backoffice.merchant.sync` to the permission table and
  `MERCHANT_SYNC_REQUESTED` to the audit catalogue.
- `database/seed.sql`, `database/prod_seed_mssql.sql`: the new permission row and its three role
  grants (see Role grants, above).
- `postman/stride-identity-service.postman_collection.json`: add the new route.
- `docs/onboarding-delivery-status.md`: note the manual resync path exists, if it documents the
  sync integration's current state.

## What's left to the builder

- Whether `MerchantController` already holds a `MerchantSyncService` field or needs one added.
- Exact wording of the portal's "missing" copy and the resync button's label/placement details
  (spacing, icon) — keep it consistent with `reference-data.tsx`'s existing tone.
- Whether `resync` needs its own confirm dialog. Precedent (`reference-data.tsx`'s "Deliver"/
  "Deliver again") has none, since it's a safe, idempotent repeat of what already happens
  automatically. Default to no confirmation; flag if that feels wrong once it's on screen.
- Test coverage on both sides: identity needs a controller/service test for `resync` (permission
  check, audit row, maps `dispatch`'s three outcomes); portal needs `resyncMerchantAction` and
  `resync-api` tests mirroring the existing reference-delivery test files, plus updating
  `route-inventory.test.ts` / `stale-edits.test.ts` if those assert on the route/permission list.

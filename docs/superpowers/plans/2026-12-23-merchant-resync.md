# On-demand merchant resync Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Let back-office staff force one merchant out to Collection, Payout and Finance on demand and see each service's outcome, closing the gap where a failed automatic sync is invisible and unrecoverable until the merchant's next edit.

**Architecture:** Identity gets a new `MerchantSyncService.resync` method (reusing the existing three-way `PaymentServiceClient.put` dispatch and `MerchantMapper`) behind a new `POST /merchants/{id}/resync` route, audited before any network call and gated by a new dedicated permission. The portal adds a server action that calls it and a "Resync" control on the merchant profile that shows the three outcomes for that visit only — no new persistence on either side, mirroring the existing `ReferenceDeliveryService`/`ReferenceDeliveryController` pattern exactly.

**Tech Stack:** Spring Boot 3.5 / Java 25 / Spring Data JPA (identity); Next.js Server Actions / Zod / Vitest (portal).

**Spec:** `docs/superpowers/specs/2026-12-23-merchant-resync-design.md` (this repo) — executors should read both.

## Global Constraints

- No automatic retry, outbox, or queue for merchant sync — this is additive to the existing fire-and-forget push, not a replacement.
- No persisted sync-attempt history on identity; the resync outcome is shown for the requesting visit only, never claimed as current state later.
- The audit row for a resync request commits before any of the three network calls starts.
- `backoffice.merchant.sync` is its own permission, not a reuse of `backoffice.merchant.edit`.
- `PSP_SUPER_ADMIN`, `PSP_CBO`, and `PSP_ONBOARDING` all hold `backoffice.merchant.sync` on both identity's seed data and the portal's role catalog.
- Reuse `MerchantSyncService`, `MerchantMapper`, and `MerchantLookup` rather than duplicating the three-way `PaymentServiceClient.put` dispatch or the merchant-not-found lookup.
- Commits and PRs never mention Claude or Anthropic.

## Review Focus

- `resync()` must read the merchant and its country/currency outside an explicit transaction (an `@EntityGraph` fetch-join), not inside one — wrapping the whole method in `@Transactional` would delay the audit commit until after the network calls, and dropping the fetch-join throws `LazyInitializationException` against a real Hibernate session. No automated test in this codebase exercises a real session for the identical trick on `CountryRepository`, so this needs a manual smoke check against the running app, not just the mocked unit tests in Task 1/2.
- A caller holding only `backoffice.merchant.edit` (not `backoffice.merchant.sync`) must get 403 from identity's `POST /merchants/{id}/resync`. No controller-level test exists for any merchant route in this codebase (permission checks are proven by eye, not MockMvc), so the `@PreAuthorize` string on the new route needs a manual read, not just a passing build.
- One or two services failing while the rest succeed must show three distinct outcomes, never collapsed into a single pass/fail — Task 2's main test asserts a mixed collection/payout/finance result.
- Resyncing a deleted or nonexistent merchant id must 404, not silently succeed or throw an unmapped exception — Task 2's not-found test.
- After a resync, the Collection/Payout tab's "missing" badge (driven by a separate live query to each service) can still say "missing" for a moment even though the resync banner says "Delivered" — expected, since the service may take time to index it, but the two panels sitting side by side needs a manual look since no component test covers this screen.

---

## Task 1: Organisation lookup with country and currency, for use outside a transaction

**Files:**
- Modify: `src/main/java/com/stride/identity/platform/organisation/OrganisationRepository.java`
- Modify: `src/main/java/com/stride/identity/merchant/service/MerchantLookup.java`
- Test: `src/test/java/com/stride/identity/merchant/service/MerchantLookupTest.java` (new)

**Interfaces:**
- Produces: `OrganisationRepository.findWithCountryByIdAndDeletedFalse(Long id): Optional<Organisation>`
- Produces: `MerchantLookup.requireWithCountry(long merchantId): Organisation` — throws `NotFoundException(MerchantLookup.MERCHANT_NOT_FOUND)` when absent or deleted

- [ ] **Step 1: Write the failing tests**

```java
package com.stride.identity.merchant.service;

import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.organisation.OrganisationRepository;
import com.stride.identity.shared.exception.NotFoundException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MerchantLookupTest {
    @Mock
    OrganisationRepository organisationRepository;

    @Test
    void requireWithCountryReturnsTheMerchantWhenFound() {
        Organisation merchant = new Organisation();
        merchant.setId(12L);
        when(organisationRepository.findWithCountryByIdAndDeletedFalse(12L)).thenReturn(Optional.of(merchant));

        assertThat(new MerchantLookup(organisationRepository).requireWithCountry(12L)).isSameAs(merchant);
    }

    @Test
    void requireWithCountryThrowsWhenMissingOrDeleted() {
        when(organisationRepository.findWithCountryByIdAndDeletedFalse(12L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> new MerchantLookup(organisationRepository).requireWithCountry(12L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage(MerchantLookup.MERCHANT_NOT_FOUND);
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `./gradlew test --tests "com.stride.identity.merchant.service.MerchantLookupTest"`
Expected: FAIL to compile — `findWithCountryByIdAndDeletedFalse` and `requireWithCountry` don't exist yet.

- [ ] **Step 3: Implement `findWithCountryByIdAndDeletedFalse` and `requireWithCountry`**

In `OrganisationRepository`, add (with `import org.springframework.data.jpa.repository.EntityGraph;`):

```java
/** The merchant with its country and the country's currency loaded, for use outside a transaction. */
@EntityGraph(attributePaths = "country.currency")
Optional<Organisation> findWithCountryByIdAndDeletedFalse(Long id);
```

In `MerchantLookup`, add alongside the existing `require`:

```java
/** The merchant with its country and currency loaded, for a caller with no open transaction. */
public Organisation requireWithCountry(long merchantId) {
    return organisationRepository.findWithCountryByIdAndDeletedFalse(merchantId)
            .orElseThrow(() -> new NotFoundException(MERCHANT_NOT_FOUND));
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `./gradlew test --tests "com.stride.identity.merchant.service.MerchantLookupTest"`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/stride/identity/platform/organisation/OrganisationRepository.java \
        src/main/java/com/stride/identity/merchant/service/MerchantLookup.java \
        src/test/java/com/stride/identity/merchant/service/MerchantLookupTest.java
git commit -m "feat(merchant): load a merchant with its country for use outside a transaction"
```

---

## Task 2: `MerchantSyncService.resync` — on-demand delivery with an audited request

**Files:**
- Create: `src/main/java/com/stride/identity/merchant/dto/MerchantSyncResult.java`
- Modify: `src/main/java/com/stride/identity/merchant/service/MerchantSyncService.java`
- Modify: `src/main/java/com/stride/identity/platform/audit/AuditAction.java`
- Modify: `.claude/skills/psp-platform/references/domain.md` (audit event catalogue)
- Modify: `src/test/java/com/stride/identity/merchant/service/MerchantSyncServiceTest.java`

**Interfaces:**
- Consumes: `MerchantLookup.requireWithCountry(long): Organisation` (Task 1), existing `MerchantMapper.toSyncRequest(Organisation): MerchantSyncRequest`, existing `AuditWriter.record(AuditEntry)`, existing `AuditEntry.performedBy(AccessSession)` builder
- Produces: `MerchantSyncService.resync(long merchantId, AccessSession actor): MerchantSyncResult`, `MerchantSyncResult { Long organisationId; Map<String, String> results; }`, `AuditAction.MERCHANT_SYNC_REQUESTED`

- [ ] **Step 1: Write the failing tests**

Update the existing `start()` in `MerchantSyncServiceTest` to the new constructor shape and add two mocks:

```java
private final MerchantLookup merchantLookup = mock(MerchantLookup.class);
private final AuditWriter auditWriter = mock(AuditWriter.class);
// ...in start():
service = new MerchantSyncService(new MerchantMapper(), merchantLookup, paymentServices, new PaymentServiceClient(), events, auditWriter);
```

Add (with the extra imports `AuditAction`, `AuditEntityType`, `AuditWriter`, `MerchantSyncResult`, `AccessSession`, `NotFoundException`, and `argThat`/`verifyNoInteractions` from Mockito):

```java
@Test
void resyncLooksUpTheMerchantAndSendsItToEachConfiguredService() {
    configure(paymentServices.getCollection(), "collection-test-token");
    configure(paymentServices.getPayout(), "payout-test-token");
    when(merchantLookup.requireWithCountry(12L)).thenReturn(merchant());
    AccessSession actor = new AccessSession(AccessSession.PrincipalType.USER, 7L, "family");

    MerchantSyncResult result = service.resync(12L, actor);

    assertThat(result.getOrganisationId()).isEqualTo(12L);
    assertThat(result.getResults()).containsEntry("collection", "DELIVERED")
            .containsEntry("payout", "DELIVERED").containsEntry("finance", "NOT_CONFIGURED");
    verify(auditWriter).record(argThat(entry -> entry.getAction() == AuditAction.MERCHANT_SYNC_REQUESTED
            && AuditEntityType.ORGANISATION.equals(entry.getEntityType()) && entry.getEntityId() == 12L));
}

@Test
void resyncThrowsWhenTheMerchantIsNotFound() {
    when(merchantLookup.requireWithCountry(99L)).thenThrow(new NotFoundException(MerchantLookup.MERCHANT_NOT_FOUND));
    AccessSession actor = new AccessSession(AccessSession.PrincipalType.USER, 7L, "family");

    assertThatThrownBy(() -> service.resync(99L, actor)).isInstanceOf(NotFoundException.class);
    verifyNoInteractions(auditWriter);
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `./gradlew test --tests "com.stride.identity.merchant.service.MerchantSyncServiceTest"`
Expected: FAIL to compile — `resync`, `MerchantSyncResult`, `AuditAction.MERCHANT_SYNC_REQUESTED`, and the new constructor don't exist yet.

- [ ] **Step 3: Implement**

`MerchantSyncResult.java`:

```java
package com.stride.identity.merchant.dto;

import java.util.Map;
import lombok.Value;

/** Each service's result for an on-demand resync the back office started. */
@Value
public class MerchantSyncResult {
    Long organisationId;
    Map<String, String> results;
}
```

`AuditAction`: add `MERCHANT_SYNC_REQUESTED` after `REFERENCE_DELIVERY_REQUESTED`.

`.claude/skills/psp-platform/references/domain.md`: add a row for `MERCHANT_SYNC_REQUESTED` next to the existing `REFERENCE_DELIVERY_REQUESTED` row (its audit event catalogue), described as the back office forcing one merchant's resync.

`MerchantSyncService`: add `merchantLookup` and `auditWriter` fields (in that order, after `merchantMapper` and before `paymentServices`/`events` respectively, so `@RequiredArgsConstructor` generates `(merchantMapper, merchantLookup, paymentServices, paymentServiceClient, events, auditWriter)`); extract the three-way dispatch out of `send` into a private `dispatch`, and add `resync`:

```java
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
public void send(MerchantSyncRequest request) {
    Map<String, String> results = dispatch(request);
    if (results.values().stream().allMatch(PaymentServiceClient.DELIVERED::equals)) {
        log.info("[MerchantSync][Send] merchant sent: organisationId={}, identityStatus={}", request.getOrganisationId(), request.getIdentityStatus());
    } else {
        log.warn("[MerchantSync][Send] merchant not sent to every service; it is sent again on its next change: "
                + "organisationId={}, identityStatus={}, results={}", request.getOrganisationId(), request.getIdentityStatus(), results);
    }
}

/** Re-sends one merchant now, on demand, audited before any network call starts. */
public MerchantSyncResult resync(long merchantId, AccessSession actor) {
    Organisation merchant = merchantLookup.requireWithCountry(merchantId);
    MerchantSyncRequest request = merchantMapper.toSyncRequest(merchant);
    auditWriter.record(AuditEntry.performedBy(actor)
            .action(AuditAction.MERCHANT_SYNC_REQUESTED)
            .entityType(AuditEntityType.ORGANISATION)
            .entityId(merchantId)
            .newValues(Map.of("identityStatus", request.getIdentityStatus()))
            .build());
    return new MerchantSyncResult(merchantId, dispatch(request));
}

private Map<String, String> dispatch(MerchantSyncRequest request) {
    String path = MERCHANTS_PATH + request.getOrganisationId();
    Map<String, String> results = new LinkedHashMap<>();
    results.put("collection", paymentServiceClient.put(paymentServices.getCollection(), path, request));
    results.put("payout", paymentServiceClient.put(paymentServices.getPayout(), path, request));
    results.put("finance", paymentServiceClient.put(paymentServices.getFinance(), path, request));
    return results;
}
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `./gradlew test --tests "com.stride.identity.merchant.service.MerchantSyncServiceTest"`
Expected: PASS (all tests, old and new)

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/stride/identity/merchant/dto/MerchantSyncResult.java \
        src/main/java/com/stride/identity/merchant/service/MerchantSyncService.java \
        src/main/java/com/stride/identity/platform/audit/AuditAction.java \
        .claude/skills/psp-platform/references/domain.md \
        src/test/java/com/stride/identity/merchant/service/MerchantSyncServiceTest.java
git commit -m "feat(merchant): add an on-demand, audited resync to Collection, Payout and Finance"
```

---

## Task 3: Resync route, permission and role grants

**Files:**
- Modify: `src/main/java/com/stride/identity/platform/accesscontrol/Permissions.java`
- Modify: `src/main/java/com/stride/identity/merchant/controller/MerchantController.java`
- Modify: `.claude/skills/psp-platform/references/domain.md` (permission table)
- Modify: `database/seed.sql`
- Modify: `database/prod_seed_mssql.sql`
- Modify: `postman/stride-identity-service.postman_collection.json`

**Interfaces:**
- Consumes: `MerchantSyncService.resync(long, AccessSession): MerchantSyncResult` (Task 2)
- Produces: `Permissions.MERCHANT_SYNC = "backoffice.merchant.sync"`, `Permissions.CAN_SYNC_MERCHANT`, route `POST /merchants/{id}/resync`

No merchant route in this codebase has a controller-level test (permission checks are proven by the service-layer tests plus a careful read of the `@PreAuthorize` string); this task's verification is a successful build plus rerunning the tests from Tasks 1–2 to confirm nothing broke.

- [ ] **Step 1: Add the permission**

In `Permissions.java`, add next to `KYB_APPROVE`/`CAN_APPROVE_KYB`:

```java
public static final String MERCHANT_SYNC = "backoffice.merchant.sync";
public static final String CAN_SYNC_MERCHANT = "hasAuthority('" + MERCHANT_SYNC + "')";
```

- [ ] **Step 2: Add the route**

In `MerchantController`, add `private final MerchantSyncService merchantSyncService;` to the field list and this method after `decideKyb`:

```java
@PostMapping("/{id}/resync")
@PreAuthorize(Permissions.CAN_SYNC_MERCHANT)
public ResponseEntity<ApiResponse<MerchantSyncResult>> resync(@PathVariable long id,
        @AuthenticationPrincipal AccessSession actor) {
    return ApiResponses.ok(merchantSyncService.resync(id, actor));
}
```

Add the matching import for `MerchantSyncResult` and `MerchantSyncService`.

- [ ] **Step 3: Run the build and the existing tests**

Run: `./gradlew test --tests "com.stride.identity.merchant.service.*" --tests "com.stride.identity.reference.*"`
Expected: BUILD SUCCESSFUL, all PASS

- [ ] **Step 4: Document the permission and grant it**

`.claude/skills/psp-platform/references/domain.md`: add a `backoffice.merchant.sync` row to the permission table, next to `backoffice.merchant.edit`/`backoffice.kyb.approve`, with roles "Onboarding officer and approver, CBO".

`database/seed.sql`:
- after line 57 (`(N'backoffice.kyb.approve', N'Approve or reject KYB'),`), add `(N'backoffice.merchant.sync', N'Resend a merchant to the services'),`
- after line 144 (`(N'PSP_SUPER_ADMIN', N'backoffice.kyb.approve'),`), add `(N'PSP_SUPER_ADMIN', N'backoffice.merchant.sync'),`
- after line 203 (`(N'PSP_CBO', N'backoffice.kyb.approve'),`), add `(N'PSP_CBO', N'backoffice.merchant.sync'),`
- after line 245 (`(N'PSP_ONBOARDING', N'backoffice.kyb.review'),`), add `(N'PSP_ONBOARDING', N'backoffice.merchant.sync'),`

`database/prod_seed_mssql.sql`: the same four insertions, at its own matching lines (72, 159, 218, 260).

`docs/onboarding-delivery-status.md`: after the paragraph ending "...the merchant's next change sends it again." (around line 104), add a short paragraph noting that `POST /merchants/{id}/resync` (`backoffice.merchant.sync`) now lets the back office force that same send on demand and returns each service's outcome in the response, without changing when the automatic send fires.

- [ ] **Step 5: Add the route to the Postman collection**

In `postman/stride-identity-service.postman_collection.json`, add a `POST {{base_url}}/merchants/{{merchant_id}}/resync` request next to the existing KYB decision request, with no body.

- [ ] **Step 6: Commit**

```bash
git add src/main/java/com/stride/identity/platform/accesscontrol/Permissions.java \
        src/main/java/com/stride/identity/merchant/controller/MerchantController.java \
        .claude/skills/psp-platform/references/domain.md \
        database/seed.sql database/prod_seed_mssql.sql \
        docs/onboarding-delivery-status.md \
        postman/stride-identity-service.postman_collection.json
git commit -m "feat(merchant): expose resync as POST /merchants/{id}/resync behind backoffice.merchant.sync"
```

---

## Task 4: Portal — permission, API client and `resyncMerchantAction`

**Files:**
- Modify: `src/lib/auth/catalog.ts`
- Modify: `src/features/merchants/api.ts`
- Modify: `src/features/merchants/service-links.ts`
- Create: `src/features/merchants/resync-actions.ts`
- Test: `src/features/merchants/resync-actions.test.ts` (new)

**Interfaces:**
- Consumes: `PERMISSIONS.merchantSync` (added here), `identityMode()`, `withSessionApi`, `createMerchantsApi`
- Produces: `createMerchantsApi(...).resync(merchantId: number, idempotencyKey: string)`, `MerchantSyncResult { organisationId: number; results: Partial<Record<DeliveryTarget, string>> }`, `resyncMerchantAction(raw: unknown): Promise<ActionResult & { result: MerchantSyncResult | null }>`

- [ ] **Step 1: Write the failing tests**

```typescript
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
vi.mock("server-only", () => ({}));
const mocks = vi.hoisted(() => ({
  grants: [] as { permissionCode: string }[],
  resync: vi.fn(),
}));
vi.mock("@/lib/auth/session-server", () => ({
  requireSession: async () => ({ user: { id: 1 }, grants: mocks.grants }),
}));
vi.mock("@/lib/api/session-api", () => ({
  withSessionApi: async () => ({ resync: mocks.resync }),
}));
import { resyncMerchantAction } from "./resync-actions";

const key = "4f9a2a5e-5d0e-4c52-9b1a-6a7e1d2c3b40";

beforeEach(() => {
  vi.stubEnv("IDENTITY_API_BASE_URL", "http://identity.test/api/v1");
  mocks.grants = [{ permissionCode: "backoffice.merchant.sync" }];
});
afterEach(() => {
  vi.unstubAllEnvs();
  vi.clearAllMocks();
});

describe("resyncMerchantAction", () => {
  it("needs identity's backoffice.merchant.sync before calling identity", async () => {
    mocks.grants = [{ permissionCode: "backoffice.merchant.edit" }];
    expect(
      await resyncMerchantAction({ merchantId: 101, idempotencyKey: key })
    ).toMatchObject({ success: false, resultCode: 403 });
    expect(mocks.resync).not.toHaveBeenCalled();
  });

  it("is unavailable without identity-service", async () => {
    vi.stubEnv("IDENTITY_API_BASE_URL", "");
    expect(
      await resyncMerchantAction({ merchantId: 101, idempotencyKey: key })
    ).toMatchObject({ resultCode: 403 });
  });

  it("returns each service's outcome, with the submission's key", async () => {
    mocks.resync.mockResolvedValue({
      resultCode: 200,
      success: true,
      message: "OK",
      data: { organisation_id: 101, results: { collection: "DELIVERED", payout: "HTTP_422", finance: "DELIVERED" } },
    });
    const result = await resyncMerchantAction({ merchantId: 101, idempotencyKey: key });
    expect(mocks.resync).toHaveBeenCalledWith(101, key);
    expect(result).toMatchObject({
      success: true,
      result: { organisationId: 101, results: { collection: "DELIVERED", payout: "HTTP_422", finance: "DELIVERED" } },
    });
  });

  it("passes identity's refusal through", async () => {
    mocks.resync.mockResolvedValue({
      resultCode: 404,
      success: false,
      message: "Merchant not found.",
      data: null,
    });
    expect(
      await resyncMerchantAction({ merchantId: 999, idempotencyKey: key })
    ).toMatchObject({ success: false, resultCode: 404, message: "Merchant not found." });
  });
});
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `npm run test:run -- resync-actions.test.ts`
Expected: FAIL — `./resync-actions` module doesn't exist yet.

- [ ] **Step 3: Add the permission**

In `src/lib/auth/catalog.ts`:
- Add `merchantSync: "backoffice.merchant.sync",` to `PERMISSIONS`, next to `merchantEdit`.
- Add `"backoffice.merchant.sync": "Resend a merchant to the services",` to the descriptions map, next to `"backoffice.merchant.edit"`.
- Add `P.merchantSync` to the `businessOps` array (covers `PSP_CBO` and, via its `...businessOps` spread, `PSP_SUPER_ADMIN`).
- Add `P.merchantSync` to `PSP_ONBOARDING`'s `permissions` list (currently `[...views, P.merchantEdit, P.kybReview]`), since that role doesn't use `businessOps`.

- [ ] **Step 4: Add the API client method**

In `src/features/merchants/api.ts`, add a schema next to `writeSchema`:

```typescript
const syncResultSchema = z.object({
  organisation_id: z.number(),
  results: z.record(z.string(), z.string()),
});
```

and a method on the object `createMerchantsApi` returns, next to `decideKyb`:

```typescript
resync: (id: number, key: string) =>
  client.request(
    { method: "POST", path: `${at(id)}/resync`, routeTemplate: "/merchants/:id/resync", token, idempotencyKey: key },
    createEnvelopeSchema(z.union([syncResultSchema, z.null()]))
  ),
```

- [ ] **Step 5: Add the `MerchantSyncResult` type**

In `src/features/merchants/service-links.ts`, add (importing `DeliveryTarget` from `@/features/reference/model`):

```typescript
import type { DeliveryTarget } from "@/features/reference/model";

export interface MerchantSyncResult {
  organisationId: number;
  results: Partial<Record<DeliveryTarget, string>>;
}
```

- [ ] **Step 6: Implement `resyncMerchantAction`**

Create `src/features/merchants/resync-actions.ts`:

```typescript
"use server";
/**
 * On-demand resync of one merchant to Collection, Payout and Finance. identity re-sends its own
 * copy and reports what each service said; the portal only starts the call and shows that visit's
 * outcome, the same way reference delivery works. Needs identity's `backoffice.merchant.sync`; identity
 * checks it again and records the request in its audit log.
 */
import { z } from "zod";
import { actionResult, invalidInput, type ActionResult } from "@/lib/api/action-result";
import { identityMode } from "@/lib/api/identity-routes";
import { withSessionApi } from "@/lib/api/session-api";
import { PERMISSIONS } from "@/lib/auth/catalog";
import { hasPermission } from "@/lib/auth/permissions";
import { requireSession } from "@/lib/auth/session-server";
import { createMerchantsApi } from "./api";
import type { MerchantSyncResult } from "./service-links";

export type ResyncMerchantActionResult = ActionResult & { result: MerchantSyncResult | null };

const input = z.object({
  merchantId: z.coerce.number().int().positive(),
  idempotencyKey: z.uuid("Refresh the page and try again"),
});

export async function resyncMerchantAction(raw: unknown): Promise<ResyncMerchantActionResult> {
  const session = await requireSession();
  if (!identityMode() || !hasPermission(session.grants, PERMISSIONS.merchantSync))
    return { ...actionResult(403, "You can't resync this merchant"), result: null };
  const parsed = input.safeParse(raw);
  if (!parsed.success) return { ...invalidInput(parsed.error, "Check the merchant"), result: null };
  const { merchantId, idempotencyKey } = parsed.data;
  try {
    const reply = await (await withSessionApi(createMerchantsApi)).resync(merchantId, idempotencyKey);
    if (!reply.success || !reply.data)
      return { ...actionResult(reply.resultCode, reply.message), result: null };
    return {
      ...actionResult(200, "Resync finished"),
      result: { organisationId: reply.data.organisation_id, results: reply.data.results },
    };
  } catch {
    return {
      ...actionResult(503, "identity-service couldn't be reached. Try again in a moment."),
      result: null,
    };
  }
}
```

- [ ] **Step 7: Run the test to verify it passes**

Run: `npm run test:run -- resync-actions.test.ts`
Expected: PASS

- [ ] **Step 8: Run the permission catalog's own tests**

Run: `npm run test:run -- catalog.test.ts`
Expected: PASS — including "give the Super admin every staff permission and no merchant one", which fails without Step 3's `businessOps` change.

- [ ] **Step 9: Commit**

```bash
git add src/lib/auth/catalog.ts src/features/merchants/api.ts src/features/merchants/service-links.ts \
        src/features/merchants/resync-actions.ts src/features/merchants/resync-actions.test.ts
git commit -m "feat(merchants): add resyncMerchantAction behind backoffice.merchant.sync"
```

---

## Task 5: Portal — Resync control and the corrected "missing" copy

**Files:**
- Modify: `src/features/merchants/components/profile/merchant-profile.tsx`
- Modify: `src/features/merchants/components/profile/service-link-tab.tsx`
- Modify: `src/app/(portal)/onboarding/merchants/[id]/page.tsx`

**Interfaces:**
- Consumes: `resyncMerchantAction` and `MerchantSyncResult` (Task 4); existing `DELIVERY_TARGETS`, `TARGET_NAMES`, `outcomeLook` from `@/features/reference/model`

No component test exists for any file under `features/merchants/components/profile` (this codebase only renders-tests shared primitives in `components/ui`/`components/portal`, never a feature screen), so this task is verified by typecheck and a manual look, not a new test file.

- [ ] **Step 1: Add `resync` to `ProfileAccess` and wire it in the page**

In `merchant-profile.tsx`, add `resync: boolean;` to the `ProfileAccess` interface, next to `enablePayouts`.

In `src/app/(portal)/onboarding/merchants/[id]/page.tsx`, add `resync: identityMode && can(PERMISSIONS.merchantSync),` to the `can={{ ... }}` block passed to `MerchantProfileView`, next to `enablePayouts`.

- [ ] **Step 2: Add the Resync control and outcome panel to the header**

In `merchant-profile.tsx`:
- Import `RefreshCw` from `lucide-react`, `resyncMerchantAction` from `../../resync-actions` (adjust the relative path to match where `decideKybAction` is imported from), `DELIVERY_TARGETS`, `TARGET_NAMES`, `outcomeLook` from `@/features/reference/model`, and `type { MerchantSyncResult }` from `../../service-links`.
- Add state next to `notice`/`tab`: `syncResult: MerchantSyncResult | null`, `syncBusy: boolean`, `syncError: string`.
- Add a handler:

```typescript
async function resync() {
  setSyncBusy(true);
  setSyncError("");
  try {
    const reply = await resyncMerchantAction({
      merchantId: profile.id,
      idempotencyKey: crypto.randomUUID(),
    });
    if (!reply.success || !reply.result) {
      setSyncError(reply.message);
      return;
    }
    setSyncResult(reply.result);
  } catch {
    setSyncError("Couldn't reach the portal. Check your connection and try again.");
  } finally {
    setSyncBusy(false);
  }
}
```

- In the header's badge row (`<div className="flex flex-wrap items-center gap-2">` holding `effective`/`stage`), add, when `identityMode && can.resync`:

```tsx
<Button variant="outline" size="sm" disabled={syncBusy} onClick={() => void resync()}>
  <RefreshCw aria-hidden="true" />
  {syncBusy ? "Resyncing…" : "Resync"}
</Button>
```

- Immediately below the header `<section>`, when `syncResult || syncError`, render a small row: on error, a `FormBanner tone="error"` with `syncError`; otherwise one `StatusBadge` per `DELIVERY_TARGETS` entry present in `syncResult.results`, labelled with `TARGET_NAMES[target]` and toned with `outcomeLook(syncResult.results[target])`.

- [ ] **Step 3: Fix the stale "missing" copy**

In `service-link-tab.tsx`, replace:

> "...hasn't been copied to {service.owner}, so its {service.name.toLowerCase()} setup can't start. Identity doesn't send merchants to the services yet; ask the platform team to provision it."

with:

> "...hasn't been copied to {service.owner} yet. Identity sends new and updated merchants automatically; if this doesn't change after a moment, try Resync above, or ask the platform team if it still doesn't."

- [ ] **Step 4: Typecheck and build**

Run: `npm run typecheck`
Expected: no errors

- [ ] **Step 5: Manual smoke check**

Start the app, open a merchant in identity mode, click Resync, and confirm: the three outcomes appear, a caller without `backoffice.merchant.sync` doesn't see the button, and the Collection/Payout tabs' copy no longer blames the platform team. This covers the Review Focus items that have no automated test (the EntityGraph fetch-join against a real session, the `@PreAuthorize` string, and the two panels' copy sitting side by side).

- [ ] **Step 6: Commit**

```bash
git add src/features/merchants/components/profile/merchant-profile.tsx \
        src/features/merchants/components/profile/service-link-tab.tsx \
        "src/app/(portal)/onboarding/merchants/[id]/page.tsx"
git commit -m "feat(merchants): add a Resync control and fix the stale missing-merchant copy"
```

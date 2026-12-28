# Merchant Portal Channel Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Let a merchant user actually sign into the merchant portal workspace: fix `/auth/me`
to include a merchant's organisation-scoped role assignments and organisation id, and gate that
sign-in behind a new, admin-granted, default-**blocked** `MERCHANT_PORTAL` channel — mirroring the
existing `BACK_OFFICE_CHANNEL` mechanism exactly.

**Architecture:** `stride-identity-service` gains one consolidated assignment-resolution method
(`ActiveRoleAssignments.usable`) that both `/auth/me` (`CurrentUserService`) and the request-header
path (`SessionGrantsResolver`) call, closing the bug where `/auth/me` dropped every merchant role;
the same class's account-level gate grows a merchant branch, default-blocked. A new,
merchant-scoped `MerchantUserService.setPortalAccess` method and endpoint let an admin grant or
block it per account, reusing the existing generic `UserChannelAccess` table. `payments-admin-dashboard`
needs no changes to pick up the `/auth/me` fix (already wired); it gets one new column and action on
the merchant Users tab to work the new endpoint.

**Tech Stack:** Java 21, Spring Boot, JPA/Hibernate, JUnit 5 + Mockito + AssertJ (`stride-identity-service`);
TypeScript, Next.js, Zod, Vitest (`payments-admin-dashboard`).

**Spec:** `stride-identity-service/docs/superpowers/specs/2026-12-26-merchant-portal-channel-design.md`

## Global Constraints

- `ChannelAccessStatus` has exactly two values: `ACTIVE`, `BLOCKED`. No new values.
- Back-office behaviour (`BACK_OFFICE_CHANNEL`'s default-allowed-absent-a-row semantics) must not
  change at all — every existing `ActiveRoleAssignmentsTest` case for it must still pass unmodified.
- A reason is required (3–255 chars, `ReasonValidator.requireReason`) for every channel-access
  change, staff or merchant.
- `AuditAction`'s own Javadoc: a value must be added to `.claude/skills/psp-platform/references/domain.md`'s
  audit event catalogue in the same change, not after.
- The new merchant endpoint follows `MerchantUserController`'s existing shape exactly:
  `@RequestMapping("/merchants/{merchantId}/users")`, `{linkId}` path variable,
  `@PreAuthorize(Permissions.CAN_MANAGE_MERCHANT_USER)`.
- The portal's `/auth/me` schema (`session-server.ts`) already parses `organisationId` as
  `z.number().optional()` — it throws on an explicit JSON `null`. The new field must use
  `@JsonInclude(JsonInclude.Include.NON_NULL)` so a null value is omitted, not sent.
- Every identity-owned response passes through the portal's `dashboardReply` (`identity-transport.ts`),
  which snake_cases every field name except its hardcoded `KEPT_KEYS` set. `organisationId` needs
  adding to that set (Task 2) or it arrives as `organisation_id` and the portal never sees it.

## Review Focus

- **A user with roles at more than one organisation** (the already-documented, deliberately
  unresolved case): `/auth/me`'s new `organisationId` must come back `null`, not an arbitrary one of
  the organisations, and `roles`/`grants` must still include every organisation's assignments (not
  silently drop the "ambiguous" ones). Covered in Task 2.
- **A merchant account with no `MERCHANT_PORTAL` row at all** (every existing merchant account,
  the instant this ships): must resolve to zero usable roles, not fall through to "allowed" the way
  the back-office branch does absent a row. Covered in Task 1.
- **A merchant admin granting/blocking portal access for a person who also belongs to another
  merchant**, from this merchant's own Users tab: must be refused the same way `unlock` and
  `resendCredentials` already refuse it, not silently affect the other merchant's user too.
  Covered in Task 3.
- **An admin blocking their own portal access** via this new action: must be refused before
  `sessions.endAllSessions` fires, not applied and then immediately log them out of their own
  session. Covered in Task 3.
- **Blocking an already-granted account takes effect immediately for a live session**, not just
  on next sign-in attempt: the existing `accountSessions.endAllSessions` call on the write path
  already guarantees this for every other channel/status change in this codebase; the new method
  must call it too. Covered in Task 3.

---

### Task 1: Generalize the channel gate and add `ActiveRoleAssignments.usable`

**Files:**
- Modify: `src/main/java/com/stride/identity/platform/account/AccountCodes.java`
- Modify: `src/main/java/com/stride/identity/platform/account/UserAccount.java`
- Modify: `src/main/java/com/stride/identity/platform/accesscontrol/ActiveRoleAssignments.java`
- Modify: `src/main/java/com/stride/identity/auth/service/SessionGrantsResolver.java`
- Test: `src/test/java/com/stride/identity/platform/accesscontrol/ActiveRoleAssignmentsTest.java`
- Test: `src/test/java/com/stride/identity/auth/service/SessionGrantsResolverTest.java` (existing
  tests only — no new ones; this task's refactor must not change its behaviour)

**Interfaces:**
- Consumes: nothing from another task.
- Produces: `AccountCodes.MERCHANT_PORTAL_CHANNEL` (`"MERCHANT_PORTAL"`); `UserAccount.isMerchant()`;
  `ActiveRoleAssignments.usable(long userAccountId): List<RoleAssignment>` — every assignment the
  account may currently use: global, or organisation-scoped while
  `isActiveMemberOf(organisationId, userAccountId)` is true. `forUser`'s own contract (account-level
  gate only, no per-assignment membership filter) is unchanged, so `RoleAssignmentAuthorityResolver`
  (a third caller, untouched by this plan) keeps working exactly as today. Tasks 2 and 3 consume
  `usable`.

- [ ] **Step 1: Write the failing tests in `ActiveRoleAssignmentsTest`**

```java
@Test
void merchantUserWithNoChannelRowHasNoUsableRoles() {
    UserAccountRepository accounts = mock(UserAccountRepository.class);
    RoleAssignmentRepository assignments = mock(RoleAssignmentRepository.class);
    UserChannelAccessRepository channels = mock(UserChannelAccessRepository.class);
    UserAccount user = new UserAccount();
    user.setId(7L);
    user.setUserType("MERCHANT");
    user.setStatus(AccountStatus.ACTIVE);
    when(accounts.findById(7L)).thenReturn(Optional.of(user));
    when(channels.findByUserAccountIdAndChannel(7L, "MERCHANT_PORTAL")).thenReturn(Optional.empty());

    var active = new ActiveRoleAssignments(assignments, accounts, mock(OrganisationUserRepository.class), channels);

    assertThat(active.forUser(7L)).isEmpty();
    verifyNoInteractions(assignments);
}

@Test
void blockedMerchantPortalUserHasNoUsableRoles() {
    // same setup as above, but channels.findByUserAccountIdAndChannel returns a BLOCKED UserChannelAccess
    // assert forUser(7L) is empty
}

@Test
void activeMerchantPortalUserKeepsUsableRoles() {
    // same setup, channels returns an ACTIVE UserChannelAccess; assignments.findActiveByUserAccountId(7L)
    // returns a one-element list; assert forUser(7L) equals that list
}

@Test
void usableKeepsGlobalAssignmentsAndDropsAnInactiveMerchantMembership() {
    // mock forUser's dependencies so forUser(7L) returns two assignments: one global
    // (organisationId null), one scoped to organisationId 3L; stub
    // organisationUserRepository so isActiveMemberOf(3L, 7L) is false; assert usable(7L)
    // contains only the global one
}
```

- [ ] **Step 2: Run `./gradlew test --tests "*.ActiveRoleAssignmentsTest"` and confirm the four new cases fail** (compile error: `isMerchant`/`"MERCHANT_PORTAL"` constant/`usable` don't exist yet, or assertion failure).

- [ ] **Step 3: Add `MERCHANT_PORTAL_CHANNEL` to `AccountCodes`**

```java
/** The merchant portal dashboard channel, the only channel a merchant user's access is set for. */
public static final String MERCHANT_PORTAL_CHANNEL = "MERCHANT_PORTAL";
```

- [ ] **Step 4: Add `isMerchant()` to `UserAccount`, mirroring `isBackOffice()`**

```java
/** A merchant account, which signs in with its merchant's own portal workspace. */
public boolean isMerchant() {
    return MerchantCodes.MERCHANT_ROLE.equals(userType);
}
```
(Import `com.stride.identity.merchant.model.MerchantCodes`.)

- [ ] **Step 5: In `ActiveRoleAssignments`, replace `backOfficeAllowed` with a generalized `channelAllowed`, called from `forUser`'s existing `accountMayUseRoles` line**

```java
private boolean channelAllowed(UserAccount account) {
    if (account.isBackOffice()) {
        return userChannelAccessRepository.findByUserAccountIdAndChannel(account.getId(), AccountCodes.BACK_OFFICE_CHANNEL)
                .map(access -> access.getStatus() != ChannelAccessStatus.BLOCKED).orElse(true);
    }
    if (account.isMerchant()) {
        return userChannelAccessRepository.findByUserAccountIdAndChannel(account.getId(), AccountCodes.MERCHANT_PORTAL_CHANNEL)
                .map(access -> access.getStatus() == ChannelAccessStatus.ACTIVE).orElse(false);
    }
    return true;
}
```
Update the one call site (`account.canUseRoles() && channelAllowed(account)`) and the class
Javadoc's third numbered rule to describe both channels.

- [ ] **Step 6: Add `usable(long userAccountId)` to `ActiveRoleAssignments`**

```java
/** Every live assignment the user may currently use: global, or merchant-scoped while they
 * remain an active member of that organisation. */
public List<RoleAssignment> usable(long userAccountId) {
    return forUser(userAccountId).stream()
            .filter(assignment -> assignment.isGlobal() || isActiveMemberOf(assignment.getOrganisationId(), userAccountId))
            .toList();
}
```

- [ ] **Step 7: Run the `ActiveRoleAssignmentsTest` tests again and confirm all pass, including the pre-existing back-office cases.**

- [ ] **Step 8: In `SessionGrantsResolver`, delete the private `liveAssignments` method and call `activeRoleAssignments.usable(session.principalId())` directly in `resolveGrants`.**

- [ ] **Step 9: Run `./gradlew test --tests "*.SessionGrantsResolverTest" --tests "*.ActiveRoleAssignmentsTest"` and confirm every existing case still passes unchanged.**

- [ ] **Step 10: Commit**

```bash
git add src/main/java/com/stride/identity/platform/account/AccountCodes.java \
        src/main/java/com/stride/identity/platform/account/UserAccount.java \
        src/main/java/com/stride/identity/platform/accesscontrol/ActiveRoleAssignments.java \
        src/main/java/com/stride/identity/auth/service/SessionGrantsResolver.java \
        src/test/java/com/stride/identity/platform/accesscontrol/ActiveRoleAssignmentsTest.java
git commit -m "add the MERCHANT_PORTAL channel gate and a shared usable-assignments method"
```

---

### Task 2: Fix `/auth/me` to include a merchant's grants and organisation id

**Pre-flight finding (ruled on before this task starts — see ledger):** the plan's Constraints
section claimed "no portal schema change needed" for `organisationId`, on the theory that
`CurrentUserResponse`'s fields serialize as camelCase like `permissionCode` already does. Checked
against `payments-admin-dashboard/src/lib/api/identity-transport.ts`: **every** identity-owned
response (including `/auth/me`) passes through `dashboardReply`, which snake_cases every top-level
field name **except** the hardcoded `KEPT_KEYS` set (`pageSize`, `totalItems`, `totalPages`,
`permissionCode`). `organisationId` is not in that set, so without a portal-side change it would
arrive as `organisation_id` and the portal's existing `organisationId: z.number().optional()`
schema would never see it — Task 2 would ship with no visible effect. Ruling: add
`"organisationId"` to `KEPT_KEYS` as part of this task, in `payments-admin-dashboard` (a sibling
repo, not this worktree) — small, and inseparable from the rest of this task's deliverable.

**Files:**
- Modify: `src/main/java/com/stride/identity/auth/dto/CurrentUserResponse.java`
- Modify: `src/main/java/com/stride/identity/auth/service/CurrentUserService.java`
- Test: `src/test/java/com/stride/identity/auth/service/CurrentUserServiceTest.java`
- Modify (sibling repo `payments-admin-dashboard`, absolute path
  `/Users/Samurai/Office/Work/Cosha/Projects/payments-admin-dashboard/src/lib/api/identity-transport.ts`):
  add `"organisationId"` to `KEPT_KEYS`.
- Test (same repo): `/Users/Samurai/Office/Work/Cosha/Projects/payments-admin-dashboard/src/lib/api/identity-transport.test.ts`

**Interfaces:**
- Consumes: `ActiveRoleAssignments.usable(long)` (Task 1).
- Produces: `CurrentUserResponse.organisationId` (`Long`, `@JsonInclude(NON_NULL)`); `roles`/`grants`
  now include organisation-scoped assignments once the account's channel allows them (same list
  `usable` returns). The portal receives `organisationId` as camelCase, matching its existing
  `session-server.ts` schema, once `KEPT_KEYS` is updated.

- [ ] **Step 1: Write the failing tests in `CurrentUserServiceTest`**

```java
@Test
void aMerchantUsersGrantsAndOrganisationIdComeFromTheirOrganisationScopedRole() {
    // active merchant account, usable() returns one organisation-scoped RoleAssignment
    // (organisationId 9L, a role with permission "merchant.dashboard.view")
    // assert response.getRoles() contains that role's code
    // assert response.getGrants() contains new CurrentUserResponse.Grant("merchant.dashboard.view")
    // assert response.getOrganisationId() equals 9L
}

@Test
void organisationIdIsNullWhenAssignmentsSpanMoreThanOneOrganisation() {
    // usable() returns two organisation-scoped assignments with different organisationIds
    // assert response.getOrganisationId() is null
}

@Test
void organisationIdIsNullForAStaffUser() {
    // usable() returns only a global assignment
    // assert response.getOrganisationId() is null
}
```

- [ ] **Step 2: Run `./gradlew test --tests "*.CurrentUserServiceTest"` and confirm the three new cases fail.**

- [ ] **Step 3: Add `organisationId` to `CurrentUserResponse`**

```java
@com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
Long organisationId;
```

- [ ] **Step 4: In `CurrentUserService.getCurrentUser`, replace the `globalRoles` computation with the full usable set, and compute `organisationId`**

```java
List<RoleAssignment> liveAssignments = activeRoleAssignments.usable(account.getId());
List<Role> roles = liveAssignments.stream().map(RoleAssignment::getRole).toList();
// ...
.organisationId(singleOrganisationIdOrNull(liveAssignments))
```
Add a private `singleOrganisationIdOrNull(List<RoleAssignment>)`, the same shape as
`SessionGrantsResolver.singleMerchantIdOrNull`: collect the distinct non-null
`RoleAssignment::getOrganisationId` values, return the one value when there's exactly one, else
null. (Two near-identical 4-line private methods in two classes is an acceptable, explicitly
noted duplication — `RoleGrant` and `RoleAssignment` are different shapes, so a shared helper
would need a functional-interface parameter for too little benefit; do not generalize further.)

- [ ] **Step 5: Run `./gradlew test --tests "*.CurrentUserServiceTest"` and confirm all pass, including pre-existing staff cases.**

- [ ] **Step 6: Commit (this repo)**

```bash
git add src/main/java/com/stride/identity/auth/dto/CurrentUserResponse.java \
        src/main/java/com/stride/identity/auth/service/CurrentUserService.java \
        src/test/java/com/stride/identity/auth/service/CurrentUserServiceTest.java
git commit -m "fix /auth/me to include a merchant's organisation-scoped grants and organisationId"
```

- [ ] **Step 7: In `payments-admin-dashboard`'s `identity-transport.test.ts`, write the failing test**

```ts
it("keeps organisationId in camelCase, like permissionCode", () => {
  const reply = dashboardReply({
    resultCode: 200,
    success: true,
    message: "OK",
    data: { organisationId: 9, roles: ["MERCHANT_CHECKER"] },
    errors: null,
  });
  expect((reply as { data: { organisationId: number } }).data.organisationId).toBe(9);
});
```

- [ ] **Step 8: Run `yarn test:run src/lib/api/identity-transport.test.ts` and confirm it fails**
  (the field arrives as `organisation_id` instead).

- [ ] **Step 9: Add `"organisationId"` to `KEPT_KEYS` in `identity-transport.ts`.**

- [ ] **Step 10: Run `yarn test:run src/lib/api/identity-transport.test.ts` and confirm it passes,
  then run `yarn lint && yarn typecheck`.**

- [ ] **Step 11: Commit (payments-admin-dashboard repo)**

```bash
git add src/lib/api/identity-transport.ts src/lib/api/identity-transport.test.ts
git commit -m "keep organisationId camelCase from identity, like permissionCode"
```

---

### Task 3: Let an admin grant or block a merchant account's portal access

**Files:**
- Modify: `src/main/java/com/stride/identity/platform/audit/AuditAction.java`
- Modify: `.claude/skills/psp-platform/references/domain.md`
- Modify: `src/main/java/com/stride/identity/merchant/service/MerchantUserService.java`
- Modify: `src/main/java/com/stride/identity/merchant/controller/MerchantUserController.java`
- Test: `src/test/java/com/stride/identity/merchant/service/MerchantUserServiceTest.java`

**Interfaces:**
- Consumes: `UserChannelAccessRequest` (existing `channel`/`status`/`reason` DTO, reused as-is);
  `UserChannelAccessRepository` (existing); `MerchantUserService`'s existing
  `requireLink`/`requireAccountChangeableHere`/`recordAudit` private helpers.
- Produces: `MerchantUserService.setPortalAccess(long merchantId, long linkId,
  UserChannelAccessRequest request, AccessSession actor, boolean mayChangeSharedAccount):
  MerchantUserResponse`; `POST /merchants/{merchantId}/users/{linkId}/portal-access`;
  `AuditAction.MERCHANT_USER_PORTAL_ACCESS_CHANGED`.

- [ ] **Step 1: Write the failing tests in `MerchantUserServiceTest`**

```java
@Test
void grantsPortalAccessAndEndsTheAccountsSessions() {
    // existing active link/account fixture; request status ACTIVE, reason "go-live"
    // call setPortalAccess(merchantId, linkId, request, actor, true)
    // verify userChannelAccessRepository.save(...) with channel MERCHANT_PORTAL, status ACTIVE
    // verify accountSessions.endAllSessions(account.getId())
    // verify auditWriter records AuditAction.MERCHANT_USER_PORTAL_ACCESS_CHANGED
}

@Test
void refusesWhenTheActorTargetsTheirOwnAccount() {
    // actor.principalId() equals the link's own userAccountId
    // assert setPortalAccess(...) throws ForbiddenException
}

@Test
void refusesAMerchantAdminChangingAnAccountSharedWithAnotherMerchant() {
    // organisationUserRepository.countByUserAccountIdAndDeletedFalse returns 2
    // call with mayChangeSharedAccount = false
    // assert throws ForbiddenException
    // (mirrors the existing requireAccountChangeableHere test for unlock/resendCredentials)
}

@Test
void refusesAnyChannelOtherThanMerchantPortal() {
    // request.getChannel() = "BACK_OFFICE"
    // assert throws ValidationException on field "channel"
}
```

- [ ] **Step 2: Run `./gradlew test --tests "*.MerchantUserServiceTest"` and confirm the four new cases fail** (method doesn't exist yet).

- [ ] **Step 3: Add `MERCHANT_USER_PORTAL_ACCESS_CHANGED` to `AuditAction`**, after `MERCHANT_USER_PASSWORD_CHANGE_REQUIRED`.

- [ ] **Step 4: Add it to `.claude/skills/psp-platform/references/domain.md`'s "Merchant users" audit-event row**, in the same comma list as `MERCHANT_USER_UNLOCKED` etc.

- [ ] **Step 5: Add the `UserChannelAccessRepository` dependency to `MerchantUserService` and implement `setPortalAccess`**, mirroring `UserService.setChannelAccess`'s shape and `unlock`'s guard sequence:

```java
@Transactional
public MerchantUserResponse setPortalAccess(long merchantId, long linkId, UserChannelAccessRequest request,
        AccessSession actor, boolean mayChangeSharedAccount) {
    OrganisationUser link = requireLink(merchantId, linkId);
    if (!AccountCodes.MERCHANT_PORTAL_CHANNEL.equals(request.getChannel())) {
        throw ValidationException.field("channel", "Use MERCHANT_PORTAL.");
    }
    UserAccount account = requireAccountChangeableHere(link, mayChangeSharedAccount);
    if (actor.isUser() && account.getId().equals(actor.principalId())) {
        throw new ForbiddenException("Ask another admin to change your access.");
    }
    String reason = ReasonValidator.requireReason("reason", request.getReason());
    ChannelAccessStatus status = ChannelAccessStatus.valueOf(request.getStatus());
    UserChannelAccess access = userChannelAccessRepository
            .findByUserAccountIdAndChannel(account.getId(), AccountCodes.MERCHANT_PORTAL_CHANNEL)
            .orElseGet(UserChannelAccess::new);
    access.setUserAccountId(account.getId());
    access.setChannel(AccountCodes.MERCHANT_PORTAL_CHANNEL);
    access.setStatus(status);
    access.setStatusDescription(reason);
    access.setUpdatedAt(DbTime.now(clock));
    userChannelAccessRepository.save(access);
    accountSessions.endAllSessions(account.getId());
    recordAudit(AuditAction.MERCHANT_USER_PORTAL_ACCESS_CHANGED, link, actor, null,
            Map.of(AuditFields.USER_ACCOUNT_ID, account.getId(), AuditFields.STATUS, request.getStatus(), AuditFields.REASON, reason));
    return toResponse(merchantId, link);
}
```

- [ ] **Step 6: Add the endpoint to `MerchantUserController`**

```java
@PostMapping("/{linkId}/portal-access")
@PreAuthorize(Permissions.CAN_MANAGE_MERCHANT_USER)
public ResponseEntity<?> setPortalAccess(@PathVariable long merchantId, @PathVariable long linkId,
        @AuthenticationPrincipal AccessSession actor, @Valid @RequestBody UserChannelAccessRequest body,
        Authentication authentication) {
    return ApiResponses.ok(merchantUserService.setPortalAccess(merchantId, linkId, body, actor, mayChangeSharedAccount(authentication)));
}
```

- [ ] **Step 7: Run `./gradlew test --tests "*.MerchantUserServiceTest"` and confirm all pass.**

- [ ] **Step 8: Run the full backend build (`./gradlew test`) once, to confirm nothing else regressed.**

- [ ] **Step 9: Commit**

```bash
git add src/main/java/com/stride/identity/platform/audit/AuditAction.java \
        .claude/skills/psp-platform/references/domain.md \
        src/main/java/com/stride/identity/merchant/service/MerchantUserService.java \
        src/main/java/com/stride/identity/merchant/controller/MerchantUserController.java \
        src/test/java/com/stride/identity/merchant/service/MerchantUserServiceTest.java
git commit -m "let an admin grant or block a merchant account's portal access"
```

---

### Task 4: Surface portal-access status on the merchant user list/detail response

**Files:**
- Modify: `src/main/java/com/stride/identity/merchant/model/MerchantUserAccess.java`
- Modify: `src/main/java/com/stride/identity/merchant/dto/MerchantUserResponse.java`
- Modify: `src/main/java/com/stride/identity/merchant/mapper/MerchantUserMapper.java`
- Modify: `src/main/java/com/stride/identity/merchant/service/MerchantUserService.java`
  (`toResponses`)
- Test: `src/test/java/com/stride/identity/merchant/service/MerchantUserServiceTest.java`

**Interfaces:**
- Consumes: `UserChannelAccessRepository.findByUserAccountIdIn` (existing).
- Produces: `MerchantUserResponse.portalAccessStatus: String` (nullable — null when no row exists,
  i.e. not yet granted), `.portalAccessStatusDescription: String` (nullable). Task 5 (the portal)
  consumes these by their serialized snake_case names, `portal_access_status` /
  `portal_access_status_description`.

- [ ] **Step 1: Write the failing test in `MerchantUserServiceTest`**

```java
@Test
void listedUsersCarryTheirPortalAccessStatus() {
    // one link/account with a MERCHANT_PORTAL UserChannelAccess row, status BLOCKED, reason "pending review"
    // another link/account with no MERCHANT_PORTAL row at all
    // call list(...) or the existing toResponses-driving method
    // assert the first response has portalAccessStatus "BLOCKED" and portalAccessStatusDescription "pending review"
    // assert the second response has portalAccessStatus null
}
```

- [ ] **Step 2: Run `./gradlew test --tests "*.MerchantUserServiceTest"` and confirm it fails** (field doesn't exist).

- [ ] **Step 3: Add `portalAccessStatus`/`portalAccessStatusDescription` (both `String`) to
  `MerchantUserAccess` and to `MerchantUserResponse`.**

- [ ] **Step 4: In `MerchantUserMapper.toUserResponse`, map them from `access.getPortalAccessStatus()`/`access.getPortalAccessStatusDescription()`.**

- [ ] **Step 5: In `MerchantUserService.toResponses`, batch-fetch channel access for `accountIds` and fold it into each account's `MerchantUserAccess`**

```java
Map<Long, UserChannelAccess> portalAccessByAccount = userChannelAccessRepository
        .findByUserAccountIdIn(accountIds).stream()
        .filter(access -> AccountCodes.MERCHANT_PORTAL_CHANNEL.equals(access.getChannel()))
        .collect(Collectors.toMap(UserChannelAccess::getUserAccountId, Function.identity()));
```
then, inside the existing per-account `MerchantUserAccess.builder()` call, add
`.portalAccessStatus(...)`/`.portalAccessStatusDescription(...)` reading from
`portalAccessByAccount.get(account.getId())`, `null` when absent.

- [ ] **Step 6: Run `./gradlew test --tests "*.MerchantUserServiceTest"` and confirm all pass.**

- [ ] **Step 7: Commit**

```bash
git add src/main/java/com/stride/identity/merchant/model/MerchantUserAccess.java \
        src/main/java/com/stride/identity/merchant/dto/MerchantUserResponse.java \
        src/main/java/com/stride/identity/merchant/mapper/MerchantUserMapper.java \
        src/main/java/com/stride/identity/merchant/service/MerchantUserService.java \
        src/test/java/com/stride/identity/merchant/service/MerchantUserServiceTest.java
git commit -m "include a merchant user's portal-access status in their response"
```

---

### Task 5: Portal — a "Portal access" column and grant/block action

**Repo:** `payments-admin-dashboard`

**Files:**
- Modify: `src/features/merchants/setup-model.ts`
- Modify: `src/features/merchants/setup-api.ts`
- Modify: `src/features/merchants/setup-actions.ts`
- Modify: `src/features/merchants/components/profile/users-tab.tsx`
- Test: `src/features/merchants/setup-actions.test.ts` (or the existing test file covering
  `merchantUserAction` — match whatever file already covers `SUSPEND`/`UNLOCK`)
- Test: `src/features/merchants/components/profile/users-tab.test.tsx` (match the existing file
  covering this component, if any)

**Interfaces:**
- Consumes: `POST /merchants/:id/users/:userId/portal-access` (Task 3); `portal_access_status` /
  `portal_access_status_description` on the users-list response (Task 4).
- Produces: `MerchantUserView.portalAccessStatus: string | null`,
  `.portalAccessStatusDescription: string | null`; two new `UserAction` literals,
  `"GRANT_PORTAL_ACCESS"` and `"BLOCK_PORTAL_ACCESS"`.

- [ ] **Step 1: Write the failing test for the new action in the file covering `merchantUserAction`**

```ts
it("grants portal access with a reason", async () => {
  // mock api().portalAccess to resolve ok
  // call merchantUserAction({ merchantId, userId, action: "GRANT_PORTAL_ACCESS", reason: "go-live", idempotencyKey })
  // assert api().portalAccess was called with (merchantId, userId, { status: "ACTIVE", reason: "go-live" }, idempotencyKey)
});

it("refuses to grant or block portal access without a reason", async () => {
  // call with action "GRANT_PORTAL_ACCESS", reason omitted
  // assert result is a fieldsRefused-shaped failure on "reason"
});
```

- [ ] **Step 2: Run the test file and confirm the two new cases fail** (`portalAccess` method and
  action branch don't exist yet).

- [ ] **Step 3: Add `portalAccessStatus: string | null` and `portalAccessStatusDescription: string | null`
  to `MerchantUserView` in `setup-model.ts`**, beside `accountStatus`.

- [ ] **Step 4: In `setup-api.ts`'s `usersSchema`, add `portal_access_status:
  z.string().nullable().optional()` and `portal_access_status_description:
  nullable.optional()`**, and map them into `portalAccessStatus`/`portalAccessStatusDescription` in
  the existing mapping function (same spot as `accountStatus`). Add the `portalAccess` client
  method, mirroring `userStatus`:

```ts
portalAccess: (id: number, userId: number, body: Body, key: string) =>
  write(
    "POST",
    `${at(id)}/users/${userId}/portal-access`,
    "/merchants/:id/users/:userId/portal-access",
    key,
    body
  ),
```

- [ ] **Step 5: In `setup-actions.ts`, add `"GRANT_PORTAL_ACCESS"` and `"BLOCK_PORTAL_ACCESS"` to
  `userActionInput`'s `action` enum, and handle them in `merchantUserAction` the same way as
  `SUSPEND`/`REACTIVATE`** (reason required via `reason.safeParse`), calling
  `(await api()).portalAccess(merchantId, userId, { channel: "MERCHANT_PORTAL", status:
  value.action === "GRANT_PORTAL_ACCESS" ? "ACTIVE" : "BLOCKED", reason: why.data }, idempotencyKey)`.

- [ ] **Step 6: Run the test file and confirm all pass.**

- [ ] **Step 7: In `users-tab.tsx`, add a "Portal access" column (derived label from
  `portalAccessStatus`: null → "Not granted", `"ACTIVE"` → "Allowed", `"BLOCKED"` → "Blocked", same
  `StatusBadge`/`statusLook` pattern the existing `accountStatus` column already uses) and a
  grant/block row action beside Suspend/Reactivate/Unlock, gated by `canEdit`, opening a
  `ConfirmActionDialog` that requires a reason and states plainly that this action affects every
  merchant the person belongs to.**

- [ ] **Step 8: Add/extend a component test asserting the new column renders the three states and
  that the action calls `merchantUserAction` with the right `action` literal and reason.**

- [ ] **Step 9: Run `yarn lint && yarn typecheck && yarn test:run src/features/merchants`.**

- [ ] **Step 10: Commit**

```bash
git add src/features/merchants/setup-model.ts \
        src/features/merchants/setup-api.ts \
        src/features/merchants/setup-actions.ts \
        src/features/merchants/components/profile/users-tab.tsx
git commit -m "add a Portal access column and grant/block action to the merchant Users tab"
```

---

### Task 6: End-to-end verification in the browser

**Files:** none (manual/browser verification only, per `psp-verify`'s methodology).

**Interfaces:**
- Consumes: everything from Tasks 1–5, both repos' dev servers running.

- [ ] **Step 1: Start both services** (`stride-identity-service` locally or against whatever this
  session's sandbox points at; `payments-admin-dashboard`'s `yarn dev`).
- [ ] **Step 2: Sign in as a back-office admin, open a merchant's Users tab, confirm the new
  "Portal access" column shows "Not granted" for every existing merchant user** (proving the
  default-blocked behaviour holds for accounts that predate this change).
- [ ] **Step 3: Grant portal access to one merchant user with a reason; confirm the column updates
  and no error is thrown.**
- [ ] **Step 4: Sign in as that merchant user; confirm they land in the Merchant workspace
  (Overview/Payouts/Collections), not "Nothing to open yet."**
- [ ] **Step 5: Block that same user's portal access from the admin side; confirm their live
  session is ended (next request redirects to sign-in).**
- [ ] **Step 6: Attempt to grant/block portal access for a user shared with another merchant (if
  the sandbox has one) from a merchant admin login lacking `backoffice.merchant.edit`; confirm it is
  refused with the expected message.**
- [ ] **Step 7: Attempt to block one's own portal access as the merchant admin themself; confirm
  it is refused rather than signing the actor out.**

---

## Self-Review

1. **Spec coverage:** `/auth/me` grants/organisationId fix → Task 2. `MERCHANT_PORTAL` channel,
   default blocked → Task 1. New grant/block endpoint with the shared-account and self-target
   guards → Task 3. Audit trail → Task 3. Portal UI (column + action) → Task 5. Verified end to
   end → Task 6. Every "Decided" bullet in the spec maps to a task; nothing in "Non-goals" is
   covered (correctly).
2. **Step scan:** every code step gives an exact signature and the specific values the spec pins
   (channel string, default booleans, audit action name); test steps name their assertions. No
   step says "handle edge cases" or leaves a type undefined.
3. **Type consistency:** `usable(long): List<RoleAssignment>` (Task 1) is the exact type Tasks 2
   and 3 consume. `MerchantUserAccess.portalAccessStatus`/`MerchantUserResponse.portalAccessStatus`
   (Task 4) match the names Task 5 reads via their serialized snake_case form. `UserAction` literals
   `"GRANT_PORTAL_ACCESS"`/`"BLOCK_PORTAL_ACCESS"` are used consistently across Task 5's steps.
4. **Review Focus:** the five listed cases (no-row-defaults-blocked, multi-org null, cross-merchant
   leak, self-lockout, immediate session end) each have an owning task and test, per the table
   above.
5. **Proportion:** six tasks, each a few files; code blocks are short (one method or one schema
   fragment each) and only appear where the spec's exact values or an established pattern pins the
   body, consistent with the spec's own length.

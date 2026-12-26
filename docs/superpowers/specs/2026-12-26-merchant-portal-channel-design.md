# Merchant portal sign-in: a real MERCHANT_PORTAL channel

## Intent

The merchant self-service portal (`payments-admin-dashboard`'s "Merchant" workspace — Overview,
Payouts, Collections, per `2026-12-25-merchant-payout-portal-design.md` in `stride-finance-service`)
is fully built and tested, but no merchant user can actually use it: every merchant lands on
"Nothing to open yet" after signing in. Root cause, traced precisely: `/auth/me`
(`CurrentUserService.getCurrentUser()`) filters role assignments to
`.filter(RoleAssignment::isGlobal)` — global meaning `organisationId == null`, i.e. staff roles
only. Every merchant role assignment carries an `organisationId`, so it is dropped before `roles`
and `grants` are computed, even though the request-authorization path
(`SessionGrantsResolver`, already live behind `POST /payouts` and every other direct merchant API
call) already resolves organisation-scoped assignments correctly.

That `/auth/me` fix alone would open merchant sign-in for every existing merchant account the
moment it ships — there has never been a channel gate for merchants, only for back-office users
(`BACK_OFFICE_CHANNEL`, `staff_channel_access`, defaulting to allowed absent an explicit block).
This design adds the missing gate — a real, admin-controlled `MERCHANT_PORTAL` channel, default
**blocked** — alongside the `/auth/me` fix, so the two ship together: fixing grants resolution
without a gate would be an uncontrolled, irreversible-feeling exposure change across every
merchant organisation at once.

## Goals

- A merchant user's role assignments (organisation-scoped) are included in `/auth/me`'s `roles`
  and `grants`, exactly as `SessionGrantsResolver` already includes them for API headers — no new
  resolution logic, one shared implementation.
- `/auth/me` returns the merchant's single `organisationId` (null when none, or when a user somehow
  holds roles at more than one — the already-documented, deliberately out-of-scope case), so the
  portal's existing `SessionUser.organisationId` (already wired, unused until now) gets a real
  value.
- A merchant account signs into the portal only once an admin has explicitly granted it
  `MERCHANT_PORTAL` channel access — mirroring `BACK_OFFICE_CHANNEL`'s mechanism exactly, but
  **opposite default**: no row, or a `BLOCKED` row, means no access; only an `ACTIVE` row opens it.
- That grant/revoke action is available from the merchant's own Users tab in the portal (Onboarding
  → a merchant → Users), beside Suspend/Reactivate/Unlock, gated by the same
  `CAN_MANAGE_MERCHANT_USER` permission those already use.
- The change is audited the same way a back-office channel change is
  (`AuditAction.STAFF_CHANNEL_CHANGED`-equivalent, with the reason required).

## Non-goals

- Per-merchant or per-role defaults (e.g. "every user at an onboarded-and-live merchant gets portal
  access automatically"). Every account is granted individually, by an admin, every time. A bulk
  "grant to all this merchant's users" action is not included; it can be added later without
  changing the underlying mechanism.
- Self-service grant requests, email notifications telling a merchant user they now have access, or
  any onboarding flow change. Granting access is purely an admin action today.
- Revisiting `organisation_user.status` (the existing per-merchant Suspend/Reactivate): that
  continues to gate whether a role counts at one merchant, unchanged. The new channel is an
  independent, platform-wide-per-account layer on top — both must be satisfied.
- The multi-organisation-per-user case: unresolved by design (same as the payout-portal design and
  `SessionGrantsResolver` already accept).

## Anti-goals

- A merchant account gaining portal access without an explicit, reasoned admin action creating an
  `ACTIVE` `MERCHANT_PORTAL` row for that specific account.
- Reusing `UserService.setChannelAccess` / `POST /users/{id}/channel-access` for this: that path's
  `requireUser` filters to `UserAccount::isBackOffice` and its validation hard-refuses any channel
  but `BACK_OFFICE`. Widening it risks the back-office-only guarantees the rest of `UserService`
  relies on. This ships as a new, merchant-scoped method and endpoint instead, reusing only the
  shared `UserChannelAccess` entity/table.
- Changing `ActiveRoleAssignments.forUser`'s existing behaviour for back-office users in any way.

## Constraints

- `staff_channel_access` (entity `UserChannelAccess`) is already generic: `user_account_id` +
  free-text `channel` + status + reason. No schema change needed — just a second channel value and
  rows written against merchant `user_account_id`s. (`UserChannelAccessRepository`'s and the
  table's naming is staff-era legacy; left alone, per "minimal reuse.")
- `ActiveRoleAssignments.forUser` today gates on `account.canUseRoles() && backOfficeAllowed(account)`,
  where `backOfficeAllowed` defaults to **allowed** when no row exists
  (`.map(...).orElse(true)`). The merchant equivalent must default to **blocked**
  (`.orElse(false)`) — the one deliberate asymmetry in this design, and the whole point of it.
- `SessionGrantsResolver.liveAssignments` already computes the correct assignment set for API
  headers: global, or organisation-scoped while `ActiveRoleAssignments.isActiveMemberOf` is true.
  It does not today apply a channel gate at all — merchant API access already works without one
  (every direct API caller, e.g. a merchant's own integration hitting `POST /payouts`, is
  unaffected by this design). The new channel gate applies specifically to the sign-in path
  (`ActiveRoleAssignments.forUser`, which both `/auth/me` and `SessionGrantsResolver` sit on top
  of) — so granting/blocking `MERCHANT_PORTAL` also affects a merchant's direct API calls once
  `forUser` is the shared gate both read from (see Decided). This is intentional: a blocked
  merchant should not reach the platform through any door, not just the portal's UI.
- `MerchantUserController` (`/merchants/{merchantId}/users/{linkId}/...`) already has the exact
  precedent shape to mirror: `{linkId}` is the `organisation_user` row;
  `changeStatus`/`unlock`/`resendCredentials`/`requirePasswordChange` all resolve it to a
  `user_account_id` via `MerchantUserService`, gated by `Permissions.CAN_MANAGE_MERCHANT_USER`.
- The portal's `/auth/me` schema (`session-server.ts`) already expects `organisationId` at the top
  level of the response and already wires it into `SessionUser.organisationId`
  (`toPortalSessionUser`). No portal schema change needed for that half.
- The portal's staff channel-access read (`src/features/staff/api.ts`) already parses a generic
  `channel_access: [{ channel, status, status_description }]` array and derives its "Back office:
  Allowed/Suspended" column by finding `channel === "BACK_OFFICE"`. The merchant Users tab will need
  the equivalent array from the merchant-user list/detail response and a derived "Portal access"
  column, the same shape.

## Approaches

| Approach | Trade-off | Decision |
|---|---|---|
| Per-account `MERCHANT_PORTAL` channel, reusing `UserChannelAccess`, default blocked | Mirrors an existing, proven mechanism exactly; one new channel value, one new endpoint; staged, reversible, per-account rollout | **Chosen** |
| One platform-wide feature flag (all merchants or none) | Smaller surface, but no staged or per-account rollout, and introduces a second, different kind of access-control mechanism (config flag) alongside the existing per-account one | Rejected |
| Reuse `UserService.setChannelAccess` directly, relaxing its back-office-only filters | Less new code, but weakens a method the rest of back-office user management relies on being staff-only; conflates two account types' management in one service | Rejected |

## Decided

- `AccountCodes.MERCHANT_PORTAL_CHANNEL = "MERCHANT_PORTAL"`, alongside the existing
  `BACK_OFFICE_CHANNEL`.
- `ActiveRoleAssignments.forUser` gains a merchant branch: for a merchant account
  (`UserAccount.isMerchant()`, new helper mirroring `isBackOffice()`), gate on a `MERCHANT_PORTAL`
  row whose status is `ACTIVE`; absent or `BLOCKED` both mean no roles. Back-office behaviour is
  byte-for-byte unchanged.
- `SessionGrantsResolver.liveAssignments` and `CurrentUserService.getCurrentUser` both switch to
  calling `ActiveRoleAssignments.forUser` (which now carries the full gate, merchant channel
  included) instead of each re-deriving "global or active member" themselves — this is also where
  `CurrentUserService`'s `isGlobal()`-only filter gets replaced, closing the original bug. One
  shared implementation, per `ActiveRoleAssignments`'s own stated purpose.
- `CurrentUserResponse` gains `organisationId` (nullable `Long`), computed the same way
  `SessionGrantsResolver.singleMerchantIdOrNull` already does (null when the live assignments span
  more than one organisation, or none). **Builder's call, settled:** the field carries
  `@JsonInclude(JsonInclude.Include.NON_NULL)`, so a null value is omitted from the response
  entirely rather than serialized as an explicit `"organisationId": null`. Without this, every
  staff session (which never resolves one) would also start sending the key with a null value,
  and the portal's existing `organisationId: z.number().optional()` schema (`session-server.ts`)
  accepts a missing key but throws on an explicit null — silently breaking sign-in for every
  staff user through `getSession()`'s catch-and-redirect-to-login path, not just failing to help
  merchants. No portal schema change needed either way once this is in place, as the Constraints
  section already assumed.
- New: `MerchantUserService.setPortalAccess(merchantId, linkId, request, actor)`, mirroring
  `UserService.setChannelAccess`'s shape (require a reason, write the `UserChannelAccess` row for
  that account against `MERCHANT_PORTAL`, end the account's sessions, audit, log) but resolving
  `linkId` → `user_account_id`. **Builder's call, settled:** this follows `unlock` /
  `resendCredentials` / `requirePasswordChange`'s precedent exactly (`requireAccountChangeableHere`
  / `mayChangeSharedAccount(authentication)`), not `changeStatus`'s — `UserChannelAccess` is
  account-scoped (`user_account_id`), the same as those three and unlike `changeStatus`'s
  link-scoped `OrganisationUser.status`. Without this guard, a merchant admin (who already holds
  `merchant.user.manage`, confirmed in `database/seed.sql`) could grant or block platform-wide
  portal access for a person who also belongs to a different merchant, from this merchant's own
  Users tab — exactly the cross-merchant leak that guard exists to prevent for the other
  account-wide actions. The method also refuses any channel but `MERCHANT_PORTAL`, same as
  `requireSupportedChannelChange` does for `BACK_OFFICE` today.
- **Builder's call, settled:** `setPortalAccess` refuses when the actor targets their own
  `user_account_id` (mirroring `UserService.setChannelAccess`'s `requireOtherUser` for the
  back-office channel), so a merchant admin cannot block their own portal access mid-session
  from this screen and have `sessions.endAllSessions` immediately sign them out. The portal's
  dialog copy should also say plainly that this action is account-wide (affects every merchant
  the person belongs to, not just this one), since it sits beside otherwise link-scoped actions
  on the same tab.
- New: `POST /merchants/{merchantId}/users/{linkId}/portal-access`,
  `@PreAuthorize(Permissions.CAN_MANAGE_MERCHANT_USER)`, same request shape as
  `UserChannelAccessRequest` (channel/status/reason — channel always `"MERCHANT_PORTAL"` here).
- Audit: a new `AuditAction` (e.g. `MERCHANT_CHANNEL_CHANGED`) rather than reusing
  `STAFF_CHANNEL_CHANGED`, so the audit log's own filters/labels stay accurate for who changed what.
- Portal: a "Portal access" column and a grant/block action on the merchant Users tab
  (`src/features/merchants/components/profile/users-tab.tsx`), reading the same
  `channel_access`-shaped array the merchant-user list/detail response already carries (once the
  backend adds it there, mirroring how `/users` already includes it for staff), gated by the same
  `canEdit` the tab's other actions use.

## Flow

```
Admin, on a merchant's Users tab → "Grant portal access" / "Block portal access" on one user
  → POST /merchants/{merchantId}/users/{linkId}/portal-access { status, reason }
  → writes/updates UserChannelAccess(user_account_id, channel="MERCHANT_PORTAL", status)
  → ends that account's sessions (a block takes effect immediately)

Merchant user signs in
  → identity-service resolves ActiveRoleAssignments.forUser: canUseRoles()
      && (isBackOffice() ? backOfficeAllowed : isMerchant() ? merchantPortalAllowed : true)
  → if MERCHANT_PORTAL is ACTIVE: assignments resolve (global ∪ active-member organisation-scoped)
  → /auth/me returns roles, grants, organisationId  →  portal lands them in the Merchant workspace
  → if MERCHANT_PORTAL is absent or BLOCKED: no assignments at all → "Nothing to open yet" still,
    but now because access was deliberately not granted, not because of a resolution bug
```

## Left to the builder

- Exact JSON field names for the new endpoint's request/response (follow
  `UserChannelAccessRequest`'s shape) and the new `AuditAction` constant's exact name.
- Whether `MerchantUserListResponse`/the single-link detail response gets the `channel_access` array
  added directly, or a separate per-user read is added — whichever fits the existing list/detail
  split in `MerchantUserService` with the least new surface.
- Exact copy for the portal's grant/block dialog and column label ("Portal access" is a placeholder).
- Test coverage: `ActiveRoleAssignmentsTest` (both branches, default-blocked for merchant), the new
  `MerchantUserService`/`MerchantUserController` tests mirroring the existing status/unlock ones,
  `CurrentUserServiceTest` for the organisationId resolution and the now-included merchant grants,
  and a portal test for the new column/action mirroring the staff one.

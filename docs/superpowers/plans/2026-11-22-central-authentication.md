# Central Authentication (sign-in + introspection) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give `com.stride.onboarding` a working username/password sign-in and a header-introspection
endpoint, so this service can act as the platform's Central Authentication service for itself and
for collection/payout's proxy — closing the gap foundation part 6 deliberately left open.

**Architecture:** A new `com.stride.onboarding.auth` package borrows the *shape* of
`com.egroup.creawmerl.platform.auth` (family-based refresh rotation, Redis lockout) and of
`vsla-identity-service`'s introspection endpoint, built fresh against `identity.sql`'s
`user_account`/`role_assignment` tables and the existing `AccessSession`/`HeaderAuthFilter`/
`RequestAuthorityResolver` skeleton (foundation part 6). New routes live under `/identity/auth/*`,
distinct from MERL's live `/auth/*`, which stays completely untouched.

**Tech Stack:** Java 25, Spring Boot 3.5 (Spring Security, Spring Data JPA), Redis
(`StringRedisTemplate`), BCrypt, JUnit 5 + Mockito + AssertJ.

**Spec:** `docs/superpowers/specs/2026-11-22-central-authentication-design.md`

## Global Constraints

- Every password/pin hash is **bcrypt**, never argon2id.
- Opaque tokens are hashed with the existing `com.stride.onboarding.shared.util.Hashing`
  (SHA-256) before ever touching Redis — never stored or logged in the clear.
- No class under `com.stride.onboarding` imports or extends anything under
  `com.egroup.creawmerl` — borrow the shape, not the class.
- New Redis keys this plan adds use a `central-auth:` prefix (not `auth:*`) — see the design doc's
  Redis-key-collision finding. The two keys foundation part 6 already wrote
  (`auth:access:`/`auth:family:`, in the existing `RedisKeys`) are untouched.
- `role_assignment.organisation_id` does not exist in the database yet (migration `V4` is written,
  not applied) — nothing in this plan queries it. Organisation-scoped grants are empty until a
  later task adds that column's query, same posture `NoAuthorityResolver` already uses.
- Test scope for this plan: **service-layer Mockito tests only.** No `@WebMvcTest`/controller-slice
  tests, no `@DataJpaTest`/repository tests — matching this project's existing test-scope
  convention and `references/testing.md`'s note that no repository-layer tests exist in this
  codebase today.

## Review Focus

- **An unknown username** must fail exactly like a wrong password (same 403, same lockout
  counting) — never reveal which one was wrong. (Task 6)
- **A locked-out subject retrying with the *correct* password** must still get 423, not a session —
  the lock, once tripped, isn't bypassed by finally getting it right. (Task 4)
- **A refresh token presented twice** (the second time after rotation) must return the *same*
  successor pair during the grace window, and revoke the whole family once the grace window has
  passed — two different behaviors depending on timing, both need their own test. (Task 5)
- **`user_account.status`** has no documented vocabulary anywhere in this repo's spec/schema docs
  (only its DDL default, `PENDING`, is known). This plan assumes `"ACTIVE"` is the sign-in-allowed
  value, by pattern with every other status column in `identity.sql`
  (`organisation.status`, `api_client.status`, `organisation_user.status` all use `ACTIVE` as the
  live state) — flagged here because a wrong guess silently locks out every real account or lets a
  disabled one sign in. Confirm before this reaches a real database. (Task 2, Task 6)
- **A principal whose `role_assignment` rows don't exist yet** (every real account, until seed data
  lands) must resolve to zero authorities, not an error — `RoleAssignmentAuthorityResolver` must
  degrade exactly like `NoAuthorityResolver` does today, never throw. (Task 3)

---

## Task 1: Shared infra additions (Redis primitives, keys, exception, config)

**Files:**
- Modify: `src/main/java/com/stride/onboarding/shared/redis/RedisUtil.java`
- Modify: `src/main/java/com/stride/onboarding/shared/redis/RedisKeys.java`
- Create: `src/main/java/com/stride/onboarding/shared/exception/LockedException.java`
- Modify: `src/main/java/com/stride/onboarding/shared/exception/ErrorCode.java`
- Create: `src/main/java/com/stride/onboarding/auth/config/AuthProperties.java`
- Create: `src/main/java/com/stride/onboarding/auth/config/AuthConfig.java`

**Interfaces:**
- Produces: `RedisUtil.increment(String key, Duration ttl): long`,
  `RedisUtil.delete(String... keys): void`, `RedisUtil.getAndDelete(String key): String`,
  `RedisUtil.setIfAbsent(String key, String value, Duration ttl): boolean`,
  `RedisUtil.deleteIfEquals(String key, String expectedValue): void`,
  `RedisUtil.addToSet(String key, String member, Duration ttl): void`,
  `RedisUtil.members(String key): Set<String>`, `RedisUtil.MARKER: String` (constant value `"1"`).
- Produces: `RedisKeys.refreshSession(String refreshHash)`, `RedisKeys.rotatedRefresh(String refreshHash)`,
  `RedisKeys.refreshLock(String refreshHash)`, `RedisKeys.spentRefresh(String refreshHash)`,
  `RedisKeys.userFamilies(long userAccountId)`, `RedisKeys.signInFailures(String subject)`,
  `RedisKeys.signInLock(String subject)` — all `"central-auth:" + ...`.
- Produces: `LockedException(String message)` → 423, `ErrorCode.ACCOUNT_LOCKED`.
- Produces: `AuthProperties` record, `@ConfigurationProperties("stride.auth")`: `accessTokenTtl`
  (default `30m`), `refreshTokenTtl` (default `7d`), `rotationGrace` (default `10s`),
  `lockoutThreshold` (default `5`), `lockoutDuration` (default `15m`).
- Produces: `@Bean("onboardingPasswordEncoder") PasswordEncoder onboardingPasswordEncoder()` →
  `new BCryptPasswordEncoder()`, in a new `com.stride.onboarding.auth.config.AuthConfig` class.
  **Named explicitly, not `passwordEncoder`:** MERL's own `SecurityConfig` already registers a
  bean of that default name; two unqualified `PasswordEncoder` beans in the same context is the
  exact `RedisUtil`/`onboardingRedisUtil` collision foundation part 6 already hit and solved the
  same way. Every consumer in this plan injects it by `@Qualifier("onboardingPasswordEncoder")`.

- [ ] **Step 1: Add the new `RedisUtil` methods**

Mirror `StringRedisTemplate`'s own primitives (`opsForValue().increment`/`setIfAbsent`,
`delete`, `opsForSet().add`/`members`) behind the signatures above. `deleteIfEquals` must be a
single atomic check-and-delete (a Lua script via `redisTemplate.execute`, matching how MERL's own
`RedisUtil` does it) — a plain get-then-delete would let the wrong request's lock get deleted.
No dedicated test, per Global Constraints' test-scope note; it's exercised by Tasks 4–5's tests
through Mockito mocks of `RedisUtil` itself, never against real Redis.

- [ ] **Step 2: Add the new `RedisKeys` methods and `LockedException`/`ErrorCode.ACCOUNT_LOCKED`**

`LockedException` follows `ForbiddenException`'s exact shape (`extends ApiException`, one
constructor, `HttpStatus.LOCKED`). `ErrorCode`'s own javadoc says not to add a value without
adding it to the spec's status table first — that rule is about the onboarding spec's own
business errors; this plan adds `ACCOUNT_LOCKED` anyway, as a ruling: Central Authentication is
deliberately outside that spec's scope by design (see the design doc), and `GlobalExceptionHandler`
dispatches on `ApiException` generically regardless of which `ErrorCode` a route raises, so one
shared enum stays the simplest option. Record this as a ruling if asked, don't re-debate it.

- [ ] **Step 3: Add `AuthProperties` and `AuthConfig`**

- [ ] **Step 4: Compile**

Run: `./gradlew compileJava`
Expected: BUILD SUCCESSFUL

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/stride/onboarding/shared/redis/RedisUtil.java \
        src/main/java/com/stride/onboarding/shared/redis/RedisKeys.java \
        src/main/java/com/stride/onboarding/shared/exception/LockedException.java \
        src/main/java/com/stride/onboarding/shared/exception/ErrorCode.java \
        src/main/java/com/stride/onboarding/auth/config/AuthProperties.java \
        src/main/java/com/stride/onboarding/auth/config/AuthConfig.java
git commit -m "feat: add Redis primitives, keys and config for central auth"
```

---

## Task 2: Identity entities and repositories

**Files:**
- Create: `src/main/java/com/stride/onboarding/auth/model/UserAccount.java`
- Create: `src/main/java/com/stride/onboarding/auth/model/Role.java`
- Create: `src/main/java/com/stride/onboarding/auth/model/Permission.java`
- Create: `src/main/java/com/stride/onboarding/auth/model/RoleAssignment.java`
- Create: `src/main/java/com/stride/onboarding/auth/repository/UserAccountRepository.java`
- Create: `src/main/java/com/stride/onboarding/auth/repository/RoleAssignmentRepository.java`

**Interfaces:**
- Produces: `UserAccount` fields — `id: Long`, `userType: String`, `personId: Long`,
  `username: String`, `passwordHash: String`, `pinHash: String`, `passwordChangeRequired: boolean`,
  `mfaEnabled: boolean`, `mfaSecret: byte[]` (`mfa_secret` is `varbinary(255)` in `identity.sql` —
  a `String` mapping risks silent binary corruption; fixed during task review), `status: String`.
  Method `canSignIn(): boolean` →
  `"ACTIVE".equals(status)` (see Review Focus — flagged assumption).
- Produces: `Role` — `id: Long`, `code: String`, `name: String`, `permissions: Set<Permission>` via
  `@ManyToMany(fetch = EAGER) @JoinTable(name = "role_permission", joinColumns = @JoinColumn(name =
  "role_id"), inverseJoinColumns = @JoinColumn(name = "permission_id"))`, plus
  `@org.hibernate.annotations.SQLJoinTableRestriction("is_deleted = 0")` on the `permissions`
  field — **not `@SQLRestriction`**, which filters the target (`permission`) table, not the join
  table; this was corrected during task review —
  `role_permission.is_deleted` exists in `identity.sql` like every other table's soft-delete
  column, and Task 3/Task 7 both call `role.getPermissions()` for real authorization decisions
  (fixed during task review). Lombok `@Getter` (project convention) — later tasks call
  `role.getPermissions()`.
- Produces: `Permission` — `id: Long`, `code: String`. Lombok `@Getter` — `permission.getCode()`.
- Produces: `RoleAssignment` — `id: Long`, `@ManyToOne role: Role`, `userAccountId: Long`,
  `apiClientId: Long` (both nullable — no `organisationId` field, per Global Constraints). Lombok
  `@Getter` — later tasks call `roleAssignment.getRole()`.
- Produces: `UserAccountRepository extends JpaRepository<UserAccount, Long>` —
  `findByUsername(String username): Optional<UserAccount>`.
- Produces: `RoleAssignmentRepository extends JpaRepository<RoleAssignment, Long>` —
  `findByUserAccountId(Long userAccountId): List<RoleAssignment>`.

- [ ] **Step 1: Write the four entities and two repositories**

Column names come verbatim from `references/schema.md`'s "Core onboarding tables"/"Access and
roles" sections. No test — entity mapping and derived Spring Data query methods, per Global
Constraints' test-scope note (`references/testing.md`: no repository-layer tests exist in this
codebase today).

- [ ] **Step 2: Compile**

Run: `./gradlew compileJava`
Expected: BUILD SUCCESSFUL

- [ ] **Step 3: Commit**

```bash
git add src/main/java/com/stride/onboarding/auth/model/ src/main/java/com/stride/onboarding/auth/repository/
git commit -m "feat: add identity entities for user_account/role/permission/role_assignment"
```

---

## Task 3: `RoleAssignmentAuthorityResolver` (replaces `NoAuthorityResolver`)

**Files:**
- Create: `src/main/java/com/stride/onboarding/auth/service/RoleAssignmentAuthorityResolver.java`
- Create: `src/test/java/com/stride/onboarding/auth/service/RoleAssignmentAuthorityResolverTest.java`
- Delete: `src/main/java/com/stride/onboarding/shared/security/NoAuthorityResolver.java`

**Interfaces:**
- Consumes: `RoleAssignmentRepository.findByUserAccountId(Long): List<RoleAssignment>` (Task 2);
  `AccessSession(principalType, principalId, familyId)` (existing); `RequestAuthorityResolver`
  interface (existing, unchanged).
- Produces: `RoleAssignmentAuthorityResolver implements RequestAuthorityResolver`,
  `@Component`, the sole bean implementing the interface after this task.

- [ ] **Step 1: Write the failing tests**

```java
@Test
void returnsPermissionCodesFromEveryRoleTheUserHoldsAcrossAssignments() {
    var session = new AccessSession(AccessSession.PrincipalType.USER, 1L, "fam");
    var editRole = roleWith("psp.merchant.edit");
    var viewRole = roleWith("psp.merchant.view");
    when(roleAssignmentRepository.findByUserAccountId(1L))
        .thenReturn(List.of(assignmentFor(editRole), assignmentFor(viewRole)));

    var authorities = resolver.resolveAuthorityCodesForRequest(session, request);

    assertThat(authorities).containsExactlyInAnyOrder("psp.merchant.edit", "psp.merchant.view");
}

@Test
void returnsEmptyWhenTheUserHasNoRoleAssignmentsYet() {
    var session = new AccessSession(AccessSession.PrincipalType.USER, 1L, "fam");
    when(roleAssignmentRepository.findByUserAccountId(1L)).thenReturn(List.of());

    assertThat(resolver.resolveAuthorityCodesForRequest(session, request)).isEmpty();
}

@Test
void returnsEmptyForAnApiClientPrincipalSinceNoAssignmentCanReferenceOneYet() {
    var session = new AccessSession(AccessSession.PrincipalType.API_CLIENT, 1L, "fam");

    assertThat(resolver.resolveAuthorityCodesForRequest(session, request)).isEmpty();
    verifyNoInteractions(roleAssignmentRepository);
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew test --tests "*.RoleAssignmentAuthorityResolverTest"`
Expected: FAIL (class under test doesn't exist yet)

- [ ] **Step 3: Implement `RoleAssignmentAuthorityResolver`**

`resolveAuthorityCodesForRequest`: for `PrincipalType.API_CLIENT`, return `List.of()` without
calling the repository (no `api_client` entity exists yet — this is the "degrade, never guess"
case the design doc's Non-goals section calls out). For `PrincipalType.USER`, load the
assignments, flatten each assignment's `role.permissions` into a deduplicated set of
`permission.code` strings.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew test --tests "*.RoleAssignmentAuthorityResolverTest"`
Expected: PASS

- [ ] **Step 5: Delete `NoAuthorityResolver` and its test, if any**

It was built explicitly to be replaced (its own javadoc: "Replace this bean once a real resolver
exists"). Check for an existing reference/test first (`grep -rl NoAuthorityResolver src`) and
remove those references too, so the build doesn't fail on a missing bean.

- [ ] **Step 6: Run the full test suite**

Run: `./gradlew test`
Expected: PASS (confirms nothing else referenced the deleted placeholder)

- [ ] **Step 7: Commit**

```bash
git add -A src/main/java/com/stride/onboarding/auth/service/RoleAssignmentAuthorityResolver.java \
           src/test/java/com/stride/onboarding/auth/service/RoleAssignmentAuthorityResolverTest.java \
           src/main/java/com/stride/onboarding/shared/security/NoAuthorityResolver.java
git commit -m "feat: resolve authorities from role_assignment, retire the placeholder"
```

---

## Task 4: `SignInLockout`

**Files:**
- Create: `src/main/java/com/stride/onboarding/auth/service/SignInLockout.java`
- Create: `src/test/java/com/stride/onboarding/auth/service/SignInLockoutTest.java`

**Interfaces:**
- Consumes: `RedisUtil` (Task 1), `RedisKeys.signInFailures`/`signInLock` (Task 1), `AuthProperties`
  (Task 1), `Hashing.hashSha256` (existing).
- Produces: `SignInLockout.subjectFor(String identifier): String`,
  `SignInLockout.requireNotLocked(String subject): void` (throws `LockedException`),
  `SignInLockout.recordFailure(String subject): RuntimeException` (returns `LockedException` once
  the threshold is hit, `ForbiddenException` otherwise — caller throws it),
  `SignInLockout.clearFailures(String subject): void`. (No account-aware overload this round —
  unlike MERL's, which also hashes a known account's id; this round's `subjectFor` always hashes
  the raw identifier, since masking "known vs. unknown account" isn't this task's job.)

- [ ] **Step 1: Write the failing tests**

```java
@Test
void doesNothingBeforeTheThreshold() {
    when(redis.increment(any(), any())).thenReturn(1L);
    RuntimeException thrown = lockout.recordFailure("subject");
    assertThat(thrown).isInstanceOf(ForbiddenException.class);
    verify(redis, never()).set(eq(RedisKeys.signInLock("subject")), any(), any());
}

@Test
void locksOnceTheThresholdIsReached() {
    when(redis.increment(any(), any())).thenReturn(5L); // properties.lockoutThreshold() == 5
    RuntimeException thrown = lockout.recordFailure("subject");
    assertThat(thrown).isInstanceOf(LockedException.class);
    verify(redis).set(eq(RedisKeys.signInLock("subject")), eq(RedisUtil.MARKER), eq(properties.lockoutDuration()));
}

@Test
void requireNotLockedThrowsWhileTheLockKeyExists() {
    when(redis.get(RedisKeys.signInLock("subject"))).thenReturn(RedisUtil.MARKER);
    assertThatThrownBy(() -> lockout.requireNotLocked("subject")).isInstanceOf(LockedException.class);
}

@Test
void requireNotLockedPassesOnceTheRightPasswordClearedFailures() {
    when(redis.get(RedisKeys.signInLock("subject"))).thenReturn(null);
    assertThatCode(() -> lockout.requireNotLocked("subject")).doesNotThrowAnyException();
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew test --tests "*.SignInLockoutTest"`
Expected: FAIL

- [ ] **Step 3: Implement `SignInLockout`**

Direct port of MERL's `SignInLockout` shape (`subjectFor`/`requireNotLocked`/`recordFailure`/
`clearFailures`), rebuilt against this module's own `RedisUtil`/`RedisKeys`/`AuthProperties`
(no `AuthMetrics` dependency this round — skip the metrics counters MERL's version has, nothing
in this design asks for them).

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew test --tests "*.SignInLockoutTest"`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/stride/onboarding/auth/service/SignInLockout.java \
        src/test/java/com/stride/onboarding/auth/service/SignInLockoutTest.java
git commit -m "feat: add Redis-only sign-in lockout"
```

---

## Task 5: `SessionService`

**Files:**
- Create: `src/main/java/com/stride/onboarding/auth/service/RotatedPairCipher.java`
- Create: `src/main/java/com/stride/onboarding/auth/dto/TokenPairResponseDto.java`
- Create: `src/main/java/com/stride/onboarding/auth/service/SessionService.java`
- Create: `src/test/java/com/stride/onboarding/auth/service/SessionServiceTest.java`

**Interfaces:**
- Consumes: `RedisUtil`/`RedisKeys` (Task 1), `AuthProperties` (Task 1), `AccessSession` (existing,
  construct with `PrincipalType.USER`), `Hashing.hashSha256` (existing).
- Produces: `TokenPairResponseDto(String accessToken, Instant accessExpireAt, String refreshToken,
  Instant refreshExpireAt)`. `SessionService.openSession(long userAccountId): TokenPairResponseDto`,
  `SessionService.refreshSession(String refreshToken): TokenPairResponseDto` (throws
  `UnauthorizedException`), `SessionService.logout(AccessSession current, String refreshToken,
  boolean allDevices): void`, `SessionService.revokeAllSessions(long userAccountId): void`.

- [ ] **Step 1: Port `RotatedPairCipher` unchanged in shape**

Same AES-GCM-sealed-under-a-key-derived-from-the-old-token approach as MERL's version (it has no
MERL-specific dependency beyond `Hashing`, which already exists in this module). No test — a pure
crypto utility exercised indirectly by Task 5's own tests below, matching MERL's own test-free
treatment of this class.

- [ ] **Step 2: Write the failing tests**

```java
@Test
void openSessionIssuesAFreshFamilyAndWritesAllFourRedisRecords() {
    var pair = sessionService.openSession(42L);
    assertThat(pair.accessToken()).isNotBlank();
    assertThat(pair.refreshToken()).isNotEqualTo(pair.accessToken());
    verify(redis).set(startsWith("central-auth:refresh:"), any(), any());
    verify(redis).addToSet(eq(RedisKeys.userFamilies(42L)), any(), any());
}

@Test
void refreshRotatesAndTheOldTokenNoLongerWorksOnceSpent() {
    var first = sessionService.openSession(42L);
    stubRefreshSessionLookup(first.refreshToken(), 42L, "fam-1");
    var second = sessionService.refreshSession(first.refreshToken());

    assertThat(second.refreshToken()).isNotEqualTo(first.refreshToken());
}

@Test
void refreshingTheSameOldTokenAgainWithinTheGraceWindowReturnsTheSameSuccessorPair() {
    var first = sessionService.openSession(42L);
    stubRefreshSessionLookup(first.refreshToken(), 42L, "fam-1");
    var rotated = sessionService.refreshSession(first.refreshToken());
    stubRotatedPairLookup(first.refreshToken(), rotated); // simulates the sealed successor still cached

    var replay = sessionService.refreshSession(first.refreshToken());

    assertThat(replay).isEqualTo(rotated);
}

@Test
void refreshingASpentTokenAfterItsSuccessorHasExpiredRevokesEveryFamily() {
    stubSpentRefreshToken("stale-refresh-hash", 42L);

    assertThatThrownBy(() -> sessionService.refreshSession("stale-refresh"))
        .isInstanceOf(UnauthorizedException.class);
    verify(redis).members(RedisKeys.userFamilies(42L));
}

@Test
void logoutWithoutAllDevicesEndsOnlyTheCurrentFamily() {
    var current = new AccessSession(AccessSession.PrincipalType.USER, 42L, "fam-1");
    sessionService.logout(current, "some-refresh-token", false);
    verify(redis).getAndDelete(RedisKeys.sessionFamily("fam-1"));
    verify(redis, never()).members(RedisKeys.userFamilies(42L));
}

@Test
void logoutWithAllDevicesRevokesEveryFamily() {
    var current = new AccessSession(AccessSession.PrincipalType.USER, 42L, "fam-1");
    when(redis.members(RedisKeys.userFamilies(42L))).thenReturn(Set.of("fam-1", "fam-2"));
    sessionService.logout(current, "some-refresh-token", true);
    verify(redis).getAndDelete(RedisKeys.sessionFamily("fam-1"));
    verify(redis).getAndDelete(RedisKeys.sessionFamily("fam-2"));
}
```

(Helper methods `stubRefreshSessionLookup`/`stubRotatedPairLookup`/`stubSpentRefreshToken` set up
the `redis.get(...)`/`redis.getAndDelete(...)` mocks the same way MERL's own `SessionServiceTest`
does for the equivalent cases — read that test for the exact JSON fixtures to mirror, since the
`RefreshSession`/`SessionFamily` record shapes are being ported too.)

- [ ] **Step 3: Run tests to verify they fail**

Run: `./gradlew test --tests "*.SessionServiceTest"`
Expected: FAIL

- [ ] **Step 4: Implement `SessionService`**

Direct port of MERL's `SessionService` (family/rotation/reuse-detection/logout/revokeAllSessions),
with `AccessSession(PrincipalType.USER, userAccountId, familyId)` replacing MERL's separate
`(userId, clientId)` fields — drop every `clientId`/`ApiClientRepository` branch (no API-client
sessions this round, per the design doc's Non-goals). Writes `AccessSession` JSON to
`RedisKeys.accessSession(...)`/`RedisKeys.sessionFamily(...)` (foundation part 6's existing keys,
unchanged) and the new `central-auth:`-prefixed keys (Task 1) for everything refresh-related.

- [ ] **Step 5: Run tests to verify they pass**

Run: `./gradlew test --tests "*.SessionServiceTest"`
Expected: PASS

- [ ] **Step 6: Commit**

```bash
git add src/main/java/com/stride/onboarding/auth/service/RotatedPairCipher.java \
        src/main/java/com/stride/onboarding/auth/dto/TokenPairResponseDto.java \
        src/main/java/com/stride/onboarding/auth/service/SessionService.java \
        src/test/java/com/stride/onboarding/auth/service/SessionServiceTest.java
git commit -m "feat: add family-based refresh-token rotation"
```

---

## Task 6: `SignInService`

**Files:**
- Create: `src/main/java/com/stride/onboarding/auth/dto/LoginRequestDto.java`
- Create: `src/main/java/com/stride/onboarding/auth/service/SignInService.java`
- Create: `src/test/java/com/stride/onboarding/auth/service/SignInServiceTest.java`

**Interfaces:**
- Consumes: `UserAccountRepository.findByUsername` (Task 2), `SignInLockout` (Task 4),
  `SessionService.openSession(long): TokenPairResponseDto` (Task 5), and the
  `@Qualifier("onboardingPasswordEncoder") PasswordEncoder` bean (Task 1) — don't inject the
  unqualified type, it's ambiguous with MERL's own `passwordEncoder` bean in the same context.
- Produces: `LoginRequestDto(String username, String password)`.
  `SignInService.login(String username, String password): TokenPairResponseDto` (throws
  `LockedException` or `ForbiddenException`).

- [ ] **Step 1: Write the failing tests**

```java
@Test
void rejectsAnUnknownUsernameWithTheSameMessageAsAWrongPassword() {
    when(userAccountRepository.findByUsername("ghost")).thenReturn(Optional.empty());
    when(passwordEncoder.matches(any(), any())).thenReturn(false);

    assertThatThrownBy(() -> signInService.login("ghost", "whatever"))
        .isInstanceOf(ForbiddenException.class)
        .hasMessageContaining("Incorrect username or password");
    verify(lockout).recordFailure(any());
}

@Test
void rejectsARightUsernameWrongPasswordTheSameWay() {
    var account = activeAccount("alice", "hashed");
    when(userAccountRepository.findByUsername("alice")).thenReturn(Optional.of(account));
    when(passwordEncoder.matches("wrong", "hashed")).thenReturn(false);

    assertThatThrownBy(() -> signInService.login("alice", "wrong")).isInstanceOf(ForbiddenException.class);
}

@Test
void rejectsEvenTheRightPasswordWhileLockedOut() {
    var account = activeAccount("alice", "hashed");
    when(userAccountRepository.findByUsername("alice")).thenReturn(Optional.of(account));
    doThrow(new LockedException("locked")).when(lockout).requireNotLocked(any());

    assertThatThrownBy(() -> signInService.login("alice", "right")).isInstanceOf(LockedException.class);
    verifyNoInteractions(passwordEncoder, sessionService);
}

@Test
void opensASessionAndClearsFailuresOnTheRightPassword() {
    var account = activeAccount("alice", "hashed"); // account.id() == 7L
    when(userAccountRepository.findByUsername("alice")).thenReturn(Optional.of(account));
    when(passwordEncoder.matches("right", "hashed")).thenReturn(true);
    when(sessionService.openSession(7L)).thenReturn(aTokenPair());

    var result = signInService.login("alice", "right");

    assertThat(result).isEqualTo(aTokenPair());
    verify(lockout).clearFailures(any());
}

@Test
void rejectsAKnownAccountThatCannotSignIn() {
    var account = accountWithStatus("alice", "hashed", "SUSPENDED"); // canSignIn() == false
    when(userAccountRepository.findByUsername("alice")).thenReturn(Optional.of(account));
    when(passwordEncoder.matches("right", "hashed")).thenReturn(true);

    assertThatThrownBy(() -> signInService.login("alice", "right")).isInstanceOf(ForbiddenException.class);
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew test --tests "*.SignInServiceTest"`
Expected: FAIL

- [ ] **Step 3: Implement `SignInService`**

Mirrors MERL's `SignInService.login` minus the OTP challenge step (per the design doc's
Non-goals — no notification dependency this round): check lockout, look up the account, compare
against a dummy bcrypt hash when the account is unknown (so timing doesn't reveal which failed —
keep this from MERL's version), check `canSignIn()`, and on success call
`sessionService.openSession(account.id())` directly instead of opening a code challenge.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew test --tests "*.SignInServiceTest"`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/stride/onboarding/auth/dto/LoginRequestDto.java \
        src/main/java/com/stride/onboarding/auth/service/SignInService.java \
        src/test/java/com/stride/onboarding/auth/service/SignInServiceTest.java
git commit -m "feat: add username/password sign-in"
```

---

## Task 7: `IntrospectionService` (the `X-User-Grants` shape)

**Files:**
- Create: `src/main/java/com/stride/onboarding/auth/dto/RoleGrant.java`
- Create: `src/main/java/com/stride/onboarding/auth/dto/UserGrants.java`
- Create: `src/main/java/com/stride/onboarding/auth/service/IntrospectionService.java`
- Create: `src/test/java/com/stride/onboarding/auth/service/IntrospectionServiceTest.java`

**Interfaces:**
- Consumes: `RoleAssignmentRepository.findByUserAccountId` (Task 2), `AccessSession` (existing),
  `ObjectMapper` (existing Spring bean).
- Produces: `RoleGrant(String role, Long organisationId)`.
  `UserGrants(Long organisationId, List<RoleGrant> roleGrants)`.
  `IntrospectionService.roleCodesFor(AccessSession session): Set<String>` (for `X-User-Roles`;
  empty for `API_CLIENT`, same reasoning as Task 3).
  `IntrospectionService.grantsFor(AccessSession session): UserGrants` (for `X-User-Grants`, as
  JSON via the injected `ObjectMapper`).

- [ ] **Step 1: Write the failing tests**

```java
@Test
void roleCodesForAUserWithTwoAssignmentsReturnsBothRoleCodesNotPermissionCodes() {
    var session = userSession(7L);
    when(roleAssignmentRepository.findByUserAccountId(7L))
        .thenReturn(List.of(assignmentFor(roleWith("ROLE_MERCHANT")), assignmentFor(roleWith("ROLE_ADMIN"))));

    assertThat(introspectionService.roleCodesFor(session)).containsExactlyInAnyOrder("ROLE_MERCHANT", "ROLE_ADMIN");
}

@Test
void roleCodesForAnApiClientPrincipalIsEmpty() {
    assertThat(introspectionService.roleCodesFor(apiClientSession(1L))).isEmpty();
}

@Test
void grantsForAUserWithNoRoleAssignmentsIsEmptyNotNull() {
    var session = userSession(7L);
    when(roleAssignmentRepository.findByUserAccountId(7L)).thenReturn(List.of());

    var grants = introspectionService.grantsFor(session);

    assertThat(grants.organisationId()).isNull();
    assertThat(grants.roleGrants()).isEmpty();
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew test --tests "*.IntrospectionServiceTest"`
Expected: FAIL

- [ ] **Step 3: Implement `IntrospectionService`**

`roleCodesFor` is a *separate* query from `RoleAssignmentAuthorityResolver` (Task 3): it reads
`role.code`, never `permission.code` — see the design doc's finding on this exact point.
`grantsFor` builds a `RoleGrant` per assignment with `organisationId = null` (Global Constraints:
the column doesn't exist yet) and an overall `organisationId = null`. Leave a clearly commented
block where a signature over the serialized grants would go:

```java
// Signing (X-User-Grants-Signed) is not implemented this round — see the design doc's
// Goals section. When it is: sign `objectMapper.writeValueAsString(grants)` here and
// return it as a second header value alongside the plain X-User-Grants.
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew test --tests "*.IntrospectionServiceTest"`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/stride/onboarding/auth/dto/RoleGrant.java \
        src/main/java/com/stride/onboarding/auth/dto/UserGrants.java \
        src/main/java/com/stride/onboarding/auth/service/IntrospectionService.java \
        src/test/java/com/stride/onboarding/auth/service/IntrospectionServiceTest.java
git commit -m "feat: add role-code and grants resolution for introspection"
```

---

## Task 8: `AuthController` and `/identity/auth/**` wiring

**Files:**
- Create: `src/main/java/com/stride/onboarding/auth/dto/RefreshTokenRequestDto.java`
- Create: `src/main/java/com/stride/onboarding/auth/controller/AuthController.java`
- Modify: `src/main/java/com/stride/onboarding/shared/security/SecurityConfig.java`

**Interfaces:**
- Consumes: `SignInService.login` (Task 6), `SessionService.refreshSession`/`logout` (Task 5),
  `IntrospectionService.roleCodesFor`/`grantsFor` (Task 7), `AccessSession` from
  `SecurityContextHolder` (existing).
- Produces: `POST /identity/auth/login`, `POST /identity/auth/refresh`, `POST /identity/auth/logout`,
  `POST /identity/auth/validate` (headers only, `200`/no body — matches
  `stride-collection-service`'s documented contract).

- [ ] **Step 1: Add `RefreshTokenRequestDto` and `AuthController`**

`login`/`refresh` delegate straight to their services and return the envelope
(`ApiResponse.ok(...)`, matching every other controller's pattern). `logout` reads the current
`AccessSession` off `SecurityContextHolder.getContext().getAuthentication().getPrincipal()`.
`validate` does the same, then calls `IntrospectionService` and sets:

```
X-User-Id: <AccessSession.principalId()>
X-User-Roles: <roleCodesFor(session), comma-joined>
X-User-Grants: <objectMapper.writeValueAsString(grantsFor(session))>
```

No test this task (controller layer — see Global Constraints).

- [ ] **Step 2: Add the `/identity/**` security chain**

In `SecurityConfig` (the existing class — see its own javadoc for why a second `@Order`'d,
`securityMatcher`-scoped chain is additive, not a conflict with MERL's catch-all): a new
`@Bean @Order(2) SecurityFilterChain identityAuthFilterChain(...)` with
`securityMatcher("/identity/**")`, `permitAll()` on `/identity/auth/login` and
`/identity/auth/refresh`, `authenticated()` on everything else under `/identity/**` (covers
`/identity/auth/logout` and `/identity/auth/validate`), reusing the same `headerAuthFilter` bean
the `/merchants/**` chain already registers.

- [ ] **Step 3: Compile**

Run: `./gradlew compileJava`
Expected: BUILD SUCCESSFUL

- [ ] **Step 4: Run the full test suite**

Run: `./gradlew test`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/stride/onboarding/auth/dto/RefreshTokenRequestDto.java \
        src/main/java/com/stride/onboarding/auth/controller/AuthController.java \
        src/main/java/com/stride/onboarding/shared/security/SecurityConfig.java
git commit -m "feat: add /identity/auth/* sign-in and introspection routes"
```

---

## After this plan

Not covered, by design (see the spec's Non-goals): the OTP challenge step and password-reset
(both need the notification module borrowed too), API-client credential exchange (needs ONB-10's
`api_client` entity), and `X-User-Grants-Signed`'s actual signature. A live end-to-end check
(`psp-verify`) against a running instance, confirming the `user_account.status` and `role.code`
assumptions this plan flagged, belongs after this plan, not inside it.

**Flagged by Task 5's review (Important, plan-level, not a defect in Task 5 itself):** a user
disabled mid-session keeps a valid, rotating refresh token until its original 7-day expiry —
`SessionService.rotate()` has no `UserAccountService`/`canSignIn()` check on every refresh the way
MERL's version does, because no such service exists under `com.stride` yet. Once one does, add
that check to `rotate()` (mirroring MERL's `SessionService.rotate()`) so a disabled account's
session is cut short on its very next refresh rather than running to the original expiry.

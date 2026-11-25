# Testing creaw-merl-backend-service

## What the suite is (decided 2026-10-27)

No database, Redis or H2 in tests. **Tests cover business logic and authorization only** (decided
2026-11-07): service tests for the rules, `RoutePermissionManagerTest` for which code each route needs,
and `SharedWebTest` for the platform's error envelope and leak guards. CI (`.github/workflows/ci.yml`)
runs `./gradlew --no-daemon test` on pushes to `development` and `main`; nothing else gates a merge.

| Kind | Pattern | Example to copy |
|---|---|---|
| Service | `@ExtendWith({MockitoExtension.class, SignedInUser.class})`; repositories, `RedisUtil` and other modules' services mocked; real mappers (`@Spy`, or constructed in setup); `@Nested` groups per behaviour; `SignedInUser.signIn(userId)` | `platform/referrals/service/ReferralServicesTest` |
| Lookup rows | `support/LookupRows` builds seeded lookup entities | |
| Authorization | `RoutePermissionManagerTest`: the code each route needs, refusals, and that every controller route has a rule | add a case for each new route's code |

**Don't write:**
- controller binding tests (routing, JSON binding, status codes): the contract and Postman cover them;
- architecture tests: module tiers and boundaries are rules checked in review (`docs/architecture.md`);
- characterisation tests that pin behaviour no rule in the change asks for;
- a second test of a rule already tested, even through another entry point.

Tests mirror the main package (`pillars/wee/service/…Test`). Name tests for the behaviour
(`@DisplayName("a reader in WEE can't see a VAWG referral")`).

## What every change needs

- **Each business rule tested once, at service level**, so the portal and field app are both covered.
- **Each new route:** a `RoutePermissionManagerTest` case for its code (and its refusals), and a
  Postman request.
- **Security assertions:** no secret, code, token or raw contact detail in the response body; masked
  values masked; another pillar's row → 404.
- **Audit:** the write method is `@Auditable` with the right `payloadIndex`, and the entity has the
  listener (the listener itself only runs under Hibernate, see below).
- **Write tests first and watch them fail** for the reason the change fixes, then make them pass.
- Never weaken, skip or delete a test to make the suite pass.

## What these tests cannot prove

Say so in the PR and the verify report whenever a change depends on one of these:

- JPQL / native SQL actually executing (`findWithFilters`, metrics repositories)
- MySQL unique keys and case-insensitive collation
- `docs/sql/` scripts running on a real database, and `creaw.sql` matching the entities
  (Hibernate `validate` at startup is the check)
- The audit listener writing rows under Hibernate
- Transaction rollback across the row, its audit row and Redis side effects

`merl-verify` covers these by starting the app on a real database and running Postman.

## Running the app and Postman locally

1. `application-local.yml` (gitignored; ask a teammate) with `merl.auth.fixed-code: "123456"`.
2. A **local, isolated** MySQL loaded with `docs/creaw.sql`, any newer `docs/sql/` scripts the branch
   adds, then `docs/api-testing/postman/qa-accounts.sql`. Never point this at dev or prod data.
3. `SPRING_PROFILES_ACTIVE=local ./gradlew bootRun`; wait for `/actuator/health` on port 8081
   (`curl -s localhost:8081/actuator/health`).
4. `newman` needs Node.js (`npm i -g newman`). Check with `newman --version` before planning a run.
5. Run folders with `--folder` (repeatable). **Folders `0`, `1` and `11` set the password, sign in and
   reload reference data**, so any domain folder needs them first:

   ```bash
   newman run docs/api-testing/postman/creaw-merl.postman_collection.json \
     --env-var baseUrl=http://localhost:8080/api/v1 \
     --folder "0. Setup: set the admin's password" --folder "1. Sign-in, tokens and profile" \
     --folder "11. Re-authentication and reference data" --folder "20. Referrals" \
     --reporters cli,json --reporter-json-export build/newman/referrals.json
   ```

6. Folder `25. Clean-up and sign-out` removes what the run created. Run it last on a shared database.

Folders: 0 setup · 1 sign-in · 2 users · 3 roles · 4 permissions · 5 role permissions · 6 role
assignments · 7 audit log · 8 pillar summaries · 9 sign out · 10 health · 11 reference data · 12 master
data · 13 participants/organisations · 14 enrolments/stage events/field submissions · 15 VAWG case work
· 16 VAWG field records · 17 WEE projects/training/grants · 18 WEE field records/graduations · 19
groups/sessions/attendance · 20 referrals · 21 WRO assessments · 22 reports · 23 feedback (needs `feedback-samples.sql`) · 24 channel API (needs `channel-samples.sql`) · 25 clean-up. Check the
collection for the exact names; they change as routes are added.

**Every new or changed route gets a Postman request** in the right folder, with a test for its status
and body. The collection's own tests check the envelope on every response.

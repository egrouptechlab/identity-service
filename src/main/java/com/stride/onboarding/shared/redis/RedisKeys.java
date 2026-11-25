package com.stride.onboarding.shared.redis;

import lombok.experimental.UtilityClass;

/**
 * Every Redis key the onboarding backend uses, in one place. Identifiers that come from users or
 * clients (tokens) are always passed in already hashed, so no credential appears in a key.
 *
 * <table>
 *   <tr><th>Key</th><th>Value</th><th>Owner</th></tr>
 *   <tr><td>{@code auth:access:<hash(token)>}</td><td>access session JSON ({@link com.stride.onboarding.shared.dto.AccessSession})</td><td>auth</td></tr>
 *   <tr><td>{@code auth:family:<familyId>}</td><td>{@code SessionFamily} JSON (the family's current refresh hash and expiry) -- not a bare marker</td><td>auth</td></tr>
 *   <tr><td>{@code central-auth:refresh:<hash(refreshToken)>}</td><td>{@code RefreshSession} JSON (user, family, refresh expiry)</td><td>auth</td></tr>
 *   <tr><td>{@code central-auth:rotated:<hash(refreshToken)>}</td><td>the rotated token pair, AES-GCM sealed under the spent token</td><td>auth</td></tr>
 *   <tr><td>{@code central-auth:refresh-lock:<hash(refreshToken)>}</td><td>the rotating request's lock-owner id</td><td>auth</td></tr>
 *   <tr><td>{@code central-auth:spent:<hash(refreshToken)>}</td><td>the user id, so a reused token can revoke their sessions</td><td>auth</td></tr>
 *   <tr><td>{@code central-auth:user-families:<userAccountId>}</td><td>a set of the user's live family ids</td><td>auth</td></tr>
 *   <tr><td>{@code central-auth:signin-failures:<subject>}</td><td>a failed-sign-in counter</td><td>auth</td></tr>
 *   <tr><td>{@code central-auth:signin-lock:<subject>}</td><td>marker: sign-in is locked for this subject</td><td>auth</td></tr>
 * </table>
 */
@UtilityClass
public class RedisKeys {

    public String accessSession(final String tokenHash) {
        return "auth:access:" + tokenHash;
    }

    public String sessionFamily(final String familyId) {
        return "auth:family:" + familyId;
    }

    public String refreshSession(final String refreshHash) {
        return "central-auth:refresh:" + refreshHash;
    }

    public String rotatedRefresh(final String refreshHash) {
        return "central-auth:rotated:" + refreshHash;
    }

    public String refreshLock(final String refreshHash) {
        return "central-auth:refresh-lock:" + refreshHash;
    }

    public String spentRefresh(final String refreshHash) {
        return "central-auth:spent:" + refreshHash;
    }

    public String userFamilies(final long userAccountId) {
        return "central-auth:user-families:" + userAccountId;
    }

    public String signInFailures(final String subject) {
        return "central-auth:signin-failures:" + subject;
    }

    public String signInLock(final String subject) {
        return "central-auth:signin-lock:" + subject;
    }
}

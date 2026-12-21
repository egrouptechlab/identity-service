package com.stride.identity.shared.redis;

import lombok.experimental.UtilityClass;

/**
 * Every Redis key the onboarding backend uses, in one place. Identifiers that come from users or
 * clients (tokens) are always passed in already hashed, so no credential appears in a key.
 *
 * <table>
 *   <caption>Redis session keys</caption>
 *   <tr><th>Key</th><th>Value</th><th>Owner</th></tr>
 *   <tr><td>{@code auth:access:<hash(token)>}</td><td>{@code AccessSession} JSON (principal type, principal id, family)</td><td>auth</td></tr>
 *   <tr><td>{@code auth:family:<familyId>}</td><td>the hash of the family's current refresh token, so revoking the family deletes it; {@code 1} for an API client's family, which has none</td><td>auth</td></tr>
 *   <tr><td>{@code central-auth:refresh:<hash(refreshToken)>}</td><td>{@code RefreshSession} JSON (user, family, refresh expiry)</td><td>auth</td></tr>
 *   <tr><td>{@code central-auth:rotated:<hash(refreshToken)>}</td><td>the rotated token pair, AES-GCM sealed under the spent token</td><td>auth</td></tr>
 *   <tr><td>{@code central-auth:refresh-lock:<hash(refreshToken)>}</td><td>the rotating request's lock-owner id</td><td>auth</td></tr>
 *   <tr><td>{@code central-auth:spent:<hash(refreshToken)>}</td><td>the user id, so a reused token can revoke their sessions</td><td>auth</td></tr>
 *   <tr><td>{@code central-auth:user-families:<userAccountId>}</td><td>a set of the user's live family ids</td><td>auth</td></tr>
 *   <tr><td>{@code central-auth:client-families:<apiClientId>}</td><td>a set of the API client's live family ids</td><td>auth</td></tr>
 *   <tr><td>{@code central-auth:signin-failures:<subject>}</td><td>a failed-sign-in counter</td><td>auth</td></tr>
 *   <tr><td>{@code central-auth:signin-lock:<subject>}</td><td>marker: sign-in is locked for this subject</td><td>auth</td></tr>
 *   <tr><td>{@code central-auth:challenge:<challengeId>}</td><td>sign-in challenge: the user account id it is for</td><td>auth</td></tr>
 *   <tr><td>{@code central-auth:challenge:<challengeId>:code}</td><td>hash of the challenge's current code</td><td>auth</td></tr>
 *   <tr><td>{@code central-auth:challenge:<challengeId>:wrong}</td><td>wrong-code counter</td><td>auth</td></tr>
 *   <tr><td>{@code central-auth:challenge:<challengeId>:resends}</td><td>resend counter</td><td>auth</td></tr>
 *   <tr><td>{@code central-auth:challenge:<challengeId>:cooldown}</td><td>resend cooldown marker</td><td>auth</td></tr>
 * </table>
 */
@UtilityClass
public class RedisKeys {

    public static String accessSession(final String tokenHash) {
        return "auth:access:" + tokenHash;
    }

    public static String sessionFamily(final String familyId) {
        return "auth:family:" + familyId;
    }

    public static String refreshSession(final String refreshHash) {
        return "central-auth:refresh:" + refreshHash;
    }

    public static String rotatedRefresh(final String refreshHash) {
        return "central-auth:rotated:" + refreshHash;
    }

    public static String refreshLock(final String refreshHash) {
        return "central-auth:refresh-lock:" + refreshHash;
    }

    public static String spentRefresh(final String refreshHash) {
        return "central-auth:spent:" + refreshHash;
    }

    public static String userFamilies(final long userAccountId) {
        return "central-auth:user-families:" + userAccountId;
    }

    public static String clientFamilies(final long apiClientId) {
        return "central-auth:client-families:" + apiClientId;
    }

    public static String signInFailures(final String subject) {
        return "central-auth:signin-failures:" + subject;
    }

    public static String signInLock(final String subject) {
        return "central-auth:signin-lock:" + subject;
    }

    public static String challenge(final String challengeId) {
        return "central-auth:challenge:" + challengeId;
    }

    public static String challengeCode(final String challengeId) {
        return challenge(challengeId) + ":code";
    }

    public static String challengeWrongCount(final String challengeId) {
        return challenge(challengeId) + ":wrong";
    }

    public static String challengeResends(final String challengeId) {
        return challenge(challengeId) + ":resends";
    }

    public static String challengeResendCooldown(final String challengeId) {
        return challenge(challengeId) + ":cooldown";
    }

    /** Every key of one sign-in challenge, to close it in one delete. */
    public static String[] allChallengeKeys(final String challengeId) {
        return new String[] {challenge(challengeId), challengeCode(challengeId), challengeWrongCount(challengeId),
                challengeResends(challengeId), challengeResendCooldown(challengeId)};
    }

}

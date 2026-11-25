package com.egroup.creawmerl.shared.redis;

import lombok.experimental.UtilityClass;

/**
 * Every Redis key the platform uses, in one place (plan, Cross-cutting rules). Identifiers that
 * come from users (usernames, emails, tokens, IPs) are always passed in already hashed, so no
 * credential or contact detail appears in a key. Time-to-live values live in the owning module's
 * {@code merl.*} properties.
 *
 * <table>
 *   <tr><th>Key</th><th>Value</th><th>Owner</th></tr>
 *   <tr><td>{@code auth:challenge:<challengeId>}</td><td>sign-in challenge JSON</td><td>auth</td></tr>
 *   <tr><td>{@code auth:challenge:<challengeId>:wrong}</td><td>wrong-code counter</td><td>auth</td></tr>
 *   <tr><td>{@code auth:user-challenges:<userId>}</td><td>set of open challenge ids</td><td>auth</td></tr>
 *   <tr><td>{@code auth:fail:<hash(lower(username))>}</td><td>failed sign-in counter</td><td>auth</td></tr>
 *   <tr><td>{@code auth:lock:<hash(lower(username))>}</td><td>sign-in lock marker</td><td>auth</td></tr>
 *   <tr><td>{@code auth:access:<hash(token)>}</td><td>access session JSON</td><td>auth</td></tr>
 *   <tr><td>{@code auth:refresh:<hash(token)>}</td><td>refresh session JSON</td><td>auth</td></tr>
 *   <tr><td>{@code auth:family:<familyId>}</td><td>current token hashes of one session family</td><td>auth</td></tr>
 *   <tr><td>{@code auth:user:<userId>}</td><td>set of the user's session family ids</td><td>auth</td></tr>
 *   <tr><td>{@code auth:rotated:<hash(oldRefresh)>}</td><td>successor pair, for the rotation grace period</td><td>auth</td></tr>
 *   <tr><td>{@code auth:spent:<hash(oldRefresh)>}</td><td>user id of a rotated refresh token, to detect reuse</td><td>auth</td></tr>
 *   <tr><td>{@code auth:refreshing:<hash(refresh)>}</td><td>short lock while one request rotates a token</td><td>auth</td></tr>
 *   <tr><td>{@code auth:challenge:<challengeId>:resends}</td><td>resend counter</td><td>auth</td></tr>
 *   <tr><td>{@code auth:challenge:<challengeId>:cooldown}</td><td>resend cooldown marker</td><td>auth</td></tr>
 *   <tr><td>{@code auth:reset:<hash(lower(email))>}</td><td>reset-code JSON</td><td>auth</td></tr>
 *   <tr><td>{@code auth:reset:<hash(lower(email))>:attempts}</td><td>wrong reset-code counter</td><td>auth</td></tr>
 *   <tr><td>{@code auth:reset:<hash(lower(email))>:cooldown}</td><td>reset request cooldown marker</td><td>auth</td></tr>
 *   <tr><td>{@code auth:reset:<hash(lower(email))>:requests}</td><td>reset request counter</td><td>auth</td></tr>
 *   <tr><td>{@code rate:client-token:<hash(clientKey)>}</td><td>third-party sign-ins in the current minute</td><td>auth</td></tr>
 *   <tr><td>{@code channel:caller:<hash(token)>}</td><td>a channel caller's participant, how they were identified, and their context refs</td><td>feedback</td></tr>
 * </table>
 */
@UtilityClass
public class RedisKeys {

    public String challenge(final String challengeId) {
        return "auth:challenge:" + challengeId;
    }

    public String challengeWrongCount(final String challengeId) {
        return challenge(challengeId) + ":wrong";
    }

    /** Every key of one sign-in challenge, to close it in one delete. */
    public String[] allChallengeKeys(final String challengeId) {
        return new String[] {challenge(challengeId), challengeWrongCount(challengeId),
                challengeResends(challengeId), challengeResendCooldown(challengeId)};
    }

    public String userChallenges(final int userId) {
        return "auth:user-challenges:" + userId;
    }

    public String signInFailures(final String identifierHash) {
        return "auth:fail:" + identifierHash;
    }

    public String signInLock(final String identifierHash) {
        return "auth:lock:" + identifierHash;
    }

    public String accessSession(final String tokenHash) {
        return "auth:access:" + tokenHash;
    }

    public String refreshSession(final String tokenHash) {
        return "auth:refresh:" + tokenHash;
    }

    public String sessionFamily(final String familyId) {
        return "auth:family:" + familyId;
    }

    public String userFamilies(final int userId) {
        return "auth:user:" + userId;
    }

    public String rotatedRefresh(final String oldTokenHash) {
        return "auth:rotated:" + oldTokenHash;
    }

    public String spentRefresh(final String oldTokenHash) {
        return "auth:spent:" + oldTokenHash;
    }

    public String refreshLock(final String tokenHash) {
        return "auth:refreshing:" + tokenHash;
    }

    public String challengeResends(final String challengeId) {
        return challenge(challengeId) + ":resends";
    }

    public String challengeResendCooldown(final String challengeId) {
        return challenge(challengeId) + ":cooldown";
    }

    public String passwordReset(final String emailHash) {
        return "auth:reset:" + emailHash;
    }

    public String passwordResetAttempts(final String emailHash) {
        return passwordReset(emailHash) + ":attempts";
    }

    public String passwordResetCooldown(final String emailHash) {
        return passwordReset(emailHash) + ":cooldown";
    }

    public String passwordResetRequests(final String emailHash) {
        return passwordReset(emailHash) + ":requests";
    }

    public String clientTokenRate(final String clientKeyHash) {
        return "rate:client-token:" + clientKeyHash;
    }

    public String channelCaller(final String tokenHash) {
        return "channel:caller:" + tokenHash;
    }

}

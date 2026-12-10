package com.stride.identity.platform.account;

import com.stride.identity.platform.notification.CommunicationOutboxWriter;
import com.stride.identity.platform.reference.StatusCodes;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.shared.util.Hashing;
import com.stride.identity.shared.util.RandomTokens;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Issues one-time merchant account setup codes and activates accounts when a code is redeemed.
 * Code changes and queued emails share the caller's database transaction.
 */
@Service
@RequiredArgsConstructor
public class AccountInvitationService {
    private static final String MERCHANT = "MERCHANT";
    private static final int RESEND_COOLDOWN_MINUTES = 5;
    private static final int INVITATION_LIFETIME_HOURS = 24;

    private final MerchantAccountInvitationRepository invitations;
    private final UserAccountRepository accounts;
    private final CommunicationOutboxWriter communication;
    private final PasswordEncoder passwords;
    private final Clock clock;

    /** Queues the first setup code within the merchant user creation transaction. */
    public void invite(UserAccount account, String email) {
        MerchantAccountInvitation invitation = new MerchantAccountInvitation();
        invitation.setUserAccountId(account.getId());
        issueInvitation(invitation, email);
        invitations.save(invitation);
    }

    /** Rate-limited replacement of an unused invitation; caller owns the merchant authorization. */
    @Transactional
    public boolean resend(UserAccount account, String email) {
        if (!isPendingMerchant(account)) {
            return false;
        }
        MerchantAccountInvitation invitation = invitations.findByUserAccountId(account.getId())
                .orElseThrow(AccountInvitationService::invalidToken);
        if (invitation.getConsumedAt() != null || !mayResend(invitation)) {
            return false;
        }
        issueInvitation(invitation, email);
        return true;
    }

    /** Redeems a setup code once, setting the password and activating the merchant account. */
    @Transactional
    public void completeInvitation(String token, String password) {
        MerchantAccountInvitation invitation = invitations.findByTokenHash(Hashing.hashSha256(token))
                .orElseThrow(AccountInvitationService::invalidToken);
        if (invitation.getConsumedAt() != null || !invitation.getExpiresAt().isAfter(now())) {
            throw invalidToken();
        }
        UserAccount account = accounts.findById(invitation.getUserAccountId())
                .orElseThrow(AccountInvitationService::invalidToken);
        if (!isPendingMerchant(account)) {
            throw invalidToken();
        }
        account.setPasswordHash(passwords.encode(password));
        account.setPasswordChangeRequired(false);
        account.setStatus(StatusCodes.ACTIVE);
        invitation.setConsumedAt(now());
    }

    private static boolean isPendingMerchant(UserAccount account) {
        return MERCHANT.equals(account.getUserType()) && StatusCodes.PENDING.equals(account.getStatus());
    }

    private boolean mayResend(MerchantAccountInvitation invitation) {
        return invitation.getLastIssuedAt() == null
                || !invitation.getLastIssuedAt().plusMinutes(RESEND_COOLDOWN_MINUTES).isAfter(now());
    }

    private void issueInvitation(MerchantAccountInvitation invitation, String email) {
        LocalDateTime issuedAt = now();
        String token = RandomTokens.urlSafe(32);
        invitation.setTokenHash(Hashing.hashSha256(token));
        invitation.setLastIssuedAt(issuedAt);
        invitation.setExpiresAt(issuedAt.plusHours(INVITATION_LIFETIME_HOURS));
        communication.requestEmail("merchant-invitation:" + invitation.getUserAccountId() + ":" + UUID.randomUUID(), email,
                "Your Stride merchant portal invitation code is: " + token
                        + ". Use it to set your password within 24 hours.");
    }

    private LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }

    private static ValidationException invalidToken() {
        return ValidationException.field("token", "Invitation code is invalid or expired.");
    }
}

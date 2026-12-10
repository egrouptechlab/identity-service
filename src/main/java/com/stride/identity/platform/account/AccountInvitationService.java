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

/** Issues and redeems one-time merchant account invitations. */
@Service
@RequiredArgsConstructor
public class AccountInvitationService {
    private final MerchantAccountInvitationRepository invitations;
    private final UserAccountRepository accounts;
    private final CommunicationOutboxWriter communication;
    private final PasswordEncoder passwords;
    private final Clock clock;

    /** Called within the merchant user creation transaction. */
    public void invite(UserAccount account, String email) {
        MerchantAccountInvitation invitation = new MerchantAccountInvitation();
        invitation.setUserAccountId(account.getId());
        issue(invitation, email);
        invitations.save(invitation);
    }

    /** Rate-limited replacement of an unused invitation; caller owns the merchant authorization. */
    @Transactional
    public boolean resend(UserAccount account, String email) {
        if (!"MERCHANT".equals(account.getUserType()) || !StatusCodes.PENDING.equals(account.getStatus())) {
            return false;
        }
        MerchantAccountInvitation invitation = invitations.lockByAccountId(account.getId())
                .orElseThrow(AccountInvitationService::invalidToken);
        if (invitation.getConsumedAt() != null ||
                (invitation.getLastIssuedAt() != null && invitation.getLastIssuedAt().plusMinutes(5).isAfter(now()))) {
            return false;
        }
        issue(invitation, email);
        return true;
    }

    @Transactional
    public void complete(String token, String password) {
        MerchantAccountInvitation invitation = invitations.lockByTokenHash(Hashing.hashSha256(token))
                .orElseThrow(AccountInvitationService::invalidToken);
        if (invitation.getConsumedAt() != null || !invitation.getExpiresAt().isAfter(now())) throw invalidToken();
        UserAccount account = accounts.findById(invitation.getUserAccountId()).orElseThrow(AccountInvitationService::invalidToken);
        if (!"MERCHANT".equals(account.getUserType()) || !StatusCodes.PENDING.equals(account.getStatus())) throw invalidToken();
        account.setPasswordHash(passwords.encode(password));
        account.setPasswordChangeRequired(false);
        account.setStatus(StatusCodes.ACTIVE);
        invitation.setConsumedAt(now());
    }

    private void issue(MerchantAccountInvitation invitation, String email) {
        String token = RandomTokens.urlSafe(32);
        invitation.setTokenHash(Hashing.hashSha256(token));
        invitation.setLastIssuedAt(now());
        invitation.setExpiresAt(now().plusHours(24));
        communication.requestEmail("merchant-invitation:" + invitation.getUserAccountId() + ":" + UUID.randomUUID(), email,
                "Your Stride merchant portal invitation code is: " + token
                        + ". Use it to set your password within 24 hours.");
    }

    private LocalDateTime now() { return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC); }
    private static ValidationException invalidToken() {
        return ValidationException.field("token", "Invitation code is invalid or expired.");
    }
}

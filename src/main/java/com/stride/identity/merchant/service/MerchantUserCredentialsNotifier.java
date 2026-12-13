package com.stride.identity.merchant.service;

import com.stride.identity.platform.notification.CommunicationOutboxWriter;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The single way a merchant user's sign-in credentials reach them (ONB-09): by SMS when a phone
 * number is on file, by email otherwise. Mirrors Collection's split between building a
 * notification and queuing it ({@link CommunicationOutboxWriter}) so the two stay independent.
 */
@Component
@RequiredArgsConstructor
public class MerchantUserCredentialsNotifier {
    private final CommunicationOutboxWriter communication;

    /**
     * @param username    the account's username (its email)
     * @param password    the plaintext password; never logged, only handed to the outbox writer
     * @param phoneNumber the person's phone number, or {@code null}/blank to deliver by email
     */
    public void sendCredentials(long userAccountId, String username, String password, String email, String phoneNumber) {
        String reference = "merchant-user-credentials:" + userAccountId + ":" + UUID.randomUUID();
        String message = "Your Stride merchant portal username is " + username + " and your initial password is "
                + password + ". You'll be asked to set a new password when you sign in.";
        if (phoneNumber != null && !phoneNumber.isBlank()) {
            communication.requestSms(reference, phoneNumber, message);
        } else {
            communication.requestEmail(reference, email, message);
        }
    }
}

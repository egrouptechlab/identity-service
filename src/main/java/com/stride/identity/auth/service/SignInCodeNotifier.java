package com.stride.identity.auth.service;

import com.stride.identity.auth.config.AuthProperties;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.notification.CommunicationOutboxWriter;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.person.PersonRepository;
import com.stride.identity.shared.exception.ServiceUnavailableException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The single way a back-office user's sign-in code reaches them: by SMS when a phone number is on
 * file, by email otherwise. Mirrors {@code MerchantUserCredentialsNotifier}; the code is never logged.
 */
@Component
@RequiredArgsConstructor
public class SignInCodeNotifier {

    private final PersonRepository personRepository;
    private final CommunicationOutboxWriter communication;
    private final AuthProperties properties;

    /**
     * Queues {@code code} for the account's person, in the caller's transaction.
     *
     * @return the person the code was sent to, so the caller can show where it went
     * @throws ServiceUnavailableException 503 when the person has no phone number or email on file
     *                                     and no fixed test code is configured
     */
    public Person sendCode(final UserAccount account, final String code) {
        Person person = personRepository.findByIdAndDeletedFalse(account.getPersonId())
                .orElseThrow(() -> new IllegalStateException("Account " + account.getId() + " has no person record"));
        boolean hasContact = hasText(person.getPhoneNumber()) || hasText(person.getEmail());
        if (hasContact) {
            String message = "Your Stride sign-in code is " + code + ". It expires in " + properties.getChallengeTtl().toMinutes()
                    + " minutes. Never share it.";
            communication.requestSmsOrEmail("sign-in-code:" + UUID.randomUUID(), person.getPhoneNumber(), person.getEmail(), message);
        } else if (!properties.hasFixedCode()) {
            throw new ServiceUnavailableException("We can't send a sign-in code: this account has no phone number or email on file.", null);
        }
        // With a fixed test code and no contact on file there is nothing to send, and nothing to protect.
        return person;
    }

    private static boolean hasText(final String value) {
        return value != null && !value.isBlank();
    }
}

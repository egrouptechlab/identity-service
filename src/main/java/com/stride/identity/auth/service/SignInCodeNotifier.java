package com.stride.identity.auth.service;

import com.stride.identity.auth.config.AuthProperties;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.notification.CommunicationOutboxWriter;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.person.PersonRepository;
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
     */
    public Person sendCode(final UserAccount account, final String code) {
        Person person = personRepository.findByIdAndDeletedFalse(account.getPersonId())
                .orElseThrow(() -> new IllegalStateException("Account " + account.getId() + " has no person record"));
        // While the code is static, an account with no phone or email on file just gets nothing sent.
        if (hasText(person.getPhoneNumber()) || hasText(person.getEmail())) {
            String message = "Your Stride sign-in code is " + code + ". It expires in " + properties.getChallengeTtl().toMinutes()
                    + " minutes. Never share it.";
            communication.requestSmsOrEmail("sign-in-code:" + UUID.randomUUID(), person.getPhoneNumber(), person.getEmail(), message);
        }
        return person;
    }

    private static boolean hasText(final String value) {
        return value != null && !value.isBlank();
    }
}

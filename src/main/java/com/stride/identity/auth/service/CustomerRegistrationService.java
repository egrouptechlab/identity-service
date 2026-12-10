package com.stride.identity.auth.service;

import com.stride.identity.auth.dto.CustomerRegistrationRequest;
import com.stride.identity.auth.dto.CustomerRegistrationResponse;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.notification.CommunicationOutboxWriter;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.person.PersonRepository;
import com.stride.identity.platform.reference.StatusCodes;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.exception.ForbiddenException;
import com.stride.identity.shared.exception.UnauthorizedException;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.shared.util.Hashing;
import com.stride.identity.shared.util.RandomTokens;
import com.stride.identity.shared.util.TextValues;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Shared identity registration; product-specific enrollment and KYC follow separately. */
@Service
@RequiredArgsConstructor
public class CustomerRegistrationService {
    private final PersonRepository people;
    private final UserAccountRepository accounts;
    private final CustomerEmailVerificationRepository verifications;
    private final CustomerProfileRepository profiles;
    private final CommunicationOutboxWriter communication;
    private final PasswordEncoder passwords;
    private final Clock clock;

    @Transactional
    public CustomerRegistrationResponse register(CustomerRegistrationRequest request) {
        String email = TextValues.lowerCaseOrNull(request.email());
        // An unverified caller must never claim a merchant or operator's existing person record.
        if (accounts.findByUsername(email).isPresent() || people.findFirstByEmailAndDeletedFalse(email).isPresent()) {
            throw ValidationException.duplicate("email", "Email is already registered.");
        }
        Person person = new Person();
        person.setFirstName(request.firstName().trim());
        person.setLastName(request.lastName().trim());
        person.setEmail(email);
        person = people.saveAndFlush(person);

        UserAccount account = new UserAccount();
        account.setUserType("CUSTOMER");
        account.setPersonId(person.getId());
        account.setUsername(email);
        account.setPasswordHash(passwords.encode(request.password()));
        account.setStatus(StatusCodes.PENDING);
        account = accounts.saveAndFlush(account);

        CustomerProfile profile = new CustomerProfile();
        profile.setUserAccountId(account.getId());
        profile.setRegisteredAt(now());
        profiles.save(profile);

        CustomerEmailVerification verification = new CustomerEmailVerification();
        verification.setUserAccountId(account.getId());
        issue(verification, email);
        verifications.save(verification);
        return new CustomerRegistrationResponse(account.getId(), account.getStatus());
    }

    /** An existing signed-in merchant or ops user opts into the shared customer identity. */
    @Transactional
    public CustomerRegistrationResponse enroll(AccessSession actor) {
        if (!actor.isUser()) throw new ForbiddenException("User sign-in required.");
        UserAccount account = accounts.findById(actor.principalId())
                .filter(UserAccount::canUseRoles)
                .orElseThrow(() -> new UnauthorizedException("Active user account required."));
        if (!profiles.existsById(account.getId())) {
            CustomerProfile profile = new CustomerProfile();
            profile.setUserAccountId(account.getId());
            profile.setRegisteredAt(now());
            profiles.save(profile);
        }
        return new CustomerRegistrationResponse(account.getId(), account.getStatus());
    }

    /** Deliberately gives the same response for unknown, active and pending accounts. */
    @Transactional
    public void resendVerification(String requestedEmail) {
        String email = TextValues.lowerCaseOrNull(requestedEmail);
        accounts.findByUsername(email)
                .filter(account -> "CUSTOMER".equals(account.getUserType()) && StatusCodes.PENDING.equals(account.getStatus()))
                .flatMap(account -> verifications.lockByAccountId(account.getId()))
                .filter(verification -> verification.getConsumedAt() == null)
                .filter(this::mayReissue)
                .ifPresent(verification -> issue(verification, email));
    }

    @Transactional
    public void verify(String token) {
        CustomerEmailVerification verification = verifications.lockByTokenHash(Hashing.hashSha256(token))
                .orElseThrow(() -> ValidationException.field("token", "Verification code is invalid or expired."));
        if (verification.getConsumedAt() != null || !verification.getExpiresAt().isAfter(now())) {
            throw ValidationException.field("token", "Verification code is invalid or expired.");
        }
        UserAccount account = accounts.findById(verification.getUserAccountId()).orElseThrow();
        if (!"CUSTOMER".equals(account.getUserType()) || !StatusCodes.PENDING.equals(account.getStatus())) {
            throw ValidationException.field("token", "Verification code is invalid or expired.");
        }
        account.setStatus(StatusCodes.ACTIVE);
        verification.setConsumedAt(now());
    }

    private boolean mayReissue(CustomerEmailVerification verification) {
        return verification.getLastIssuedAt() == null || !verification.getLastIssuedAt().plusMinutes(5).isAfter(now());
    }

    private void issue(CustomerEmailVerification verification, String email) {
        String token = RandomTokens.urlSafe(32);
        verification.setTokenHash(Hashing.hashSha256(token));
        verification.setLastIssuedAt(now());
        verification.setExpiresAt(now().plusHours(24));
        communication.requestEmail("customer-registration:" + verification.getUserAccountId() + ":" + UUID.randomUUID(), email,
                "Your Stride verification code is: " + token + ". It expires in 24 hours.");
    }

    private LocalDateTime now() { return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC); }
}

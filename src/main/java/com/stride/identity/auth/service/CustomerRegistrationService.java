package com.stride.identity.auth.service;

import com.stride.identity.auth.dto.CustomerRegistrationRequest;
import com.stride.identity.auth.dto.CustomerRegistrationResponse;
import com.stride.identity.auth.model.CustomerEmailVerification;
import com.stride.identity.auth.model.CustomerProfile;
import com.stride.identity.auth.repository.CustomerEmailVerificationRepository;
import com.stride.identity.auth.repository.CustomerProfileRepository;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.notification.CommunicationOutboxWriter;
import com.stride.identity.platform.person.NewPerson;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.person.PersonIdTypes;
import com.stride.identity.platform.person.PersonService;
import com.stride.identity.platform.reference.CountryRepository;
import com.stride.identity.platform.reference.StatusCodes;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.exception.ForbiddenException;
import com.stride.identity.shared.exception.UnauthorizedException;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.shared.util.DbTime;
import com.stride.identity.shared.util.Sha256Hasher;
import com.stride.identity.shared.util.RandomTokens;
import com.stride.identity.shared.util.RowVersions;
import com.stride.identity.shared.util.TextNormaliser;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates a shared customer account and verifies its email address. Product enrollment and KYC
 * are separate workflows. Each write and its communication request share one transaction.
 *
 * <p>Registration always creates a new {@code CUSTOMER} account. Staff and merchant users enroll
 * instead, which adds a customer profile to the account they already have.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CustomerRegistrationService {
    private static final String CUSTOMER = "CUSTOMER";
    private static final int RESEND_COOLDOWN_MINUTES = 5;
    private static final int VERIFICATION_LIFETIME_HOURS = 24;
    private static final String VERIFICATION_MESSAGE = "Your Stride verification code is: %s. It expires in %d hours.";

    private final PersonService personService;
    private final CountryRepository countryRepository;
    private final UserAccountRepository userAccountRepository;
    private final CustomerEmailVerificationRepository customerEmailVerificationRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final CommunicationOutboxWriter communication;
    private final PasswordEncoder passwords;
    private final Clock clock;

    /** Registers a new person and pending account, then queues one verification email. */
    @Transactional
    public CustomerRegistrationResponse register(CustomerRegistrationRequest request) {
        String email = TextNormaliser.lowerCaseOrNull(request.getEmail());
        if (userAccountRepository.findByUsername(email).isPresent()) {
            throw ValidationException.duplicate("email", "Email is already registered.");
        }
        requireSupportedIdDocument(request);
        Person person = personService.createSelfRegistered(toNewPerson(request), request.getCountryCode());

        UserAccount account = new UserAccount();
        account.setUserType(CUSTOMER);
        account.setPersonId(person.getId());
        account.setUsername(email);
        account.setPasswordHash(passwords.encode(request.getPassword()));
        account.setStatus(StatusCodes.PENDING);
        account.setCreatedAt(clock.instant());
        account.setUpdatedAt(account.getCreatedAt());
        account = userAccountRepository.saveAndFlush(account);

        CustomerProfile profile = new CustomerProfile();
        profile.setUserAccountId(account.getId());
        profile.setRegisteredAt(now());
        customerProfileRepository.save(profile);

        CustomerEmailVerification verification = new CustomerEmailVerification();
        verification.setUserAccountId(account.getId());
        issueVerificationCode(verification, email);
        customerEmailVerificationRepository.save(verification);
        return new CustomerRegistrationResponse(account.getId(), account.getStatus());
    }

    /** Adds a customer profile to an existing signed-in merchant or operations account. */
    @Transactional
    public CustomerRegistrationResponse enroll(AccessSession actor) {
        if (!actor.isUser()) {
            throw new ForbiddenException("User sign-in required.");
        }
        UserAccount account = userAccountRepository.findById(actor.getPrincipalId())
                .filter(UserAccount::canUseRoles)
                .orElseThrow(() -> new UnauthorizedException("Active user account required."));
        if (!customerProfileRepository.existsById(account.getId())) {
            CustomerProfile profile = new CustomerProfile();
            profile.setUserAccountId(account.getId());
            profile.setRegisteredAt(now());
            customerProfileRepository.save(profile);
        }
        return new CustomerRegistrationResponse(account.getId(), account.getStatus());
    }

    /**
     * Queues another code only for an eligible pending customer. Callers get the same response
     * whether the email exists or not, so this method must not reveal account existence.
     */
    @Transactional
    public void resendVerification(String requestedEmail) {
        String email = TextNormaliser.lowerCaseOrNull(requestedEmail);
        userAccountRepository.findByUsername(email)
                .filter(CustomerRegistrationService::isPendingCustomer)
                .flatMap(account -> customerEmailVerificationRepository.findByUserAccountId(account.getId()))
                .filter(verification -> verification.getConsumedAt() == null && mayReissue(verification))
                .ifPresent(verification -> issueVerificationCode(verification, email));
    }

    /** Redeems a one-time code and activates its pending customer account. */
    @Transactional
    public void verifyEmail(String token) {
        CustomerEmailVerification verification = customerEmailVerificationRepository.findByTokenHash(Sha256Hasher.hashSha256(token))
                .orElseThrow(CustomerRegistrationService::invalidVerificationCode);
        if (verification.getConsumedAt() != null || !verification.getExpiresAt().isAfter(now())) {
            throw invalidVerificationCode();
        }
        UserAccount account = userAccountRepository.findById(verification.getUserAccountId())
                .orElseThrow(() -> accountMissing(verification));
        if (!isPendingCustomer(account)) {
            throw invalidVerificationCode();
        }
        account.setStatus(StatusCodes.ACTIVE);
        account.setUpdatedAt(RowVersions.nextUpdatedAt(account.getUpdatedAt(), clock));
        verification.setConsumedAt(now());
        verification.setUpdatedAt(DbTime.now(clock));
    }

    private void requireSupportedIdDocument(CustomerRegistrationRequest request) {
        if (countryRepository.findByCountryCodeAndDeletedFalse(request.getCountryCode()).isEmpty()) {
            throw ValidationException.field("countryCode", "Choose a supported country.");
        }
        if (!PersonIdTypes.ALL.contains(request.getIdType())) {
            throw ValidationException.field("idType", "Choose a supported ID type.");
        }
    }

    private static NewPerson toNewPerson(CustomerRegistrationRequest request) {
        return NewPerson.builder()
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .gender(request.getGender())
                .idType(request.getIdType())
                .idNumber(request.getIdNumber())
                .phoneNumber(request.getPhoneNumber())
                .email(request.getEmail())
                .build();
    }

    private boolean mayReissue(CustomerEmailVerification verification) {
        return verification.getLastIssuedAt() == null
                || !verification.getLastIssuedAt().plusMinutes(RESEND_COOLDOWN_MINUTES).isAfter(now());
    }

    private static boolean isPendingCustomer(UserAccount account) {
        return CUSTOMER.equals(account.getUserType()) && StatusCodes.PENDING.equals(account.getStatus());
    }

    private void issueVerificationCode(CustomerEmailVerification verification, String email) {
        LocalDateTime issuedAt = now();
        String token = RandomTokens.urlSafe(32);
        verification.setTokenHash(Sha256Hasher.hashSha256(token));
        verification.setLastIssuedAt(issuedAt);
        verification.setUpdatedAt(DbTime.now(clock));
        verification.setExpiresAt(issuedAt.plusHours(VERIFICATION_LIFETIME_HOURS));
        communication.requestEmail("customer-registration:" + verification.getUserAccountId() + ":" + UUID.randomUUID(), email,
                VERIFICATION_MESSAGE.formatted(token, VERIFICATION_LIFETIME_HOURS));
    }

    private LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }

    /** The caller can't fix a missing account, so they get the usual refusal and the log says what is wrong. */
    private static ValidationException accountMissing(CustomerEmailVerification verification) {
        log.warn("[Customers][Verify] verification refers to a missing account: verificationId={}, accountId={}",
                verification.getId(), verification.getUserAccountId());
        return invalidVerificationCode();
    }

    private static ValidationException invalidVerificationCode() {
        return ValidationException.field("token", "Verification code is invalid or expired.");
    }
}

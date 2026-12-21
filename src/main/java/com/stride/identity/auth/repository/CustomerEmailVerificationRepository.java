package com.stride.identity.auth.repository;

import com.stride.identity.auth.model.CustomerEmailVerification;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Stores short-lived customer email verification records. */
public interface CustomerEmailVerificationRepository extends JpaRepository<CustomerEmailVerification, Long> {
    /** Looks up the hashed code; the service checks expiry and single use. */
    Optional<CustomerEmailVerification> findByTokenHash(String tokenHash);

    /** Finds the current code for an account before a permitted resend. */
    Optional<CustomerEmailVerification> findByUserAccountId(Long accountId);
}

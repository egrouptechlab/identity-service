package com.stride.identity.auth.repository;

import com.stride.identity.auth.model.CustomerEmailVerification;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

/**
 * Stores short-lived customer email verification records. Both lookups lock the row until the
 * transaction ends, so two redemptions (or a redemption and a resend) of one code run one after
 * the other: the second sees the first's {@code consumedAt} and is refused.
 */
public interface CustomerEmailVerificationRepository extends JpaRepository<CustomerEmailVerification, Long> {
    /** Looks up the hashed code; the service checks expiry and single use. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<CustomerEmailVerification> findByTokenHash(String tokenHash);

    /** Finds the current code for an account before a permitted resend. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<CustomerEmailVerification> findByUserAccountId(Long accountId);
}

package com.stride.identity.platform.account;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MerchantAccountInvitationRepository extends JpaRepository<MerchantAccountInvitation, Long> {
    /** Looks up the hashed code; the service checks expiry and single use. */
    Optional<MerchantAccountInvitation> findByTokenHash(String tokenHash);

    /** Finds the current invitation for an account before a permitted resend. */
    Optional<MerchantAccountInvitation> findByUserAccountId(Long accountId);
}

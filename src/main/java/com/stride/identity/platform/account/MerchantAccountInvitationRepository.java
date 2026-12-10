package com.stride.identity.platform.account;

import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MerchantAccountInvitationRepository extends JpaRepository<MerchantAccountInvitation, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from MerchantAccountInvitation i where i.tokenHash = :tokenHash")
    Optional<MerchantAccountInvitation> lockByTokenHash(String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from MerchantAccountInvitation i where i.userAccountId = :accountId")
    Optional<MerchantAccountInvitation> lockByAccountId(Long accountId);
}

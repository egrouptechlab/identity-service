package com.stride.identity.auth.service;

import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerEmailVerificationRepository extends JpaRepository<CustomerEmailVerification, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from CustomerEmailVerification v where v.tokenHash = :tokenHash")
    Optional<CustomerEmailVerification> lockByTokenHash(String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from CustomerEmailVerification v where v.userAccountId = :accountId")
    Optional<CustomerEmailVerification> lockByAccountId(Long accountId);
}

package com.stride.onboarding.auth.repository;

import com.stride.onboarding.auth.model.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    Optional<UserAccount> findByUsername(String username);
    Optional<UserAccount> findByUserTypeAndPersonId(String userType, Long personId);
}

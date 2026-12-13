package com.stride.identity.platform.account;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.List;

/** Spring Data repository for central-authentication user accounts. */
public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    Optional<UserAccount> findByUsername(String username);
    Optional<UserAccount> findByUserTypeAndPersonId(String userType, Long personId);
    List<UserAccount> findByUserType(String userType);
}

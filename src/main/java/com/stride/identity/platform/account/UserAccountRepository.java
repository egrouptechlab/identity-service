package com.stride.identity.platform.account;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.List;

/** Spring Data repository for central-authentication user accounts. */
public interface UserAccountRepository
        extends
            JpaRepository<UserAccount, Long>,
            org.springframework.data.jpa.repository.JpaSpecificationExecutor<UserAccount> {

    Optional<UserAccount> findByUsername(String username);
    Optional<UserAccount> findByUserTypeAndPersonId(String userType, Long personId);
    List<UserAccount> findByUserType(String userType);

    /** Accounts of one type per status, for a list's totals. */
    @org.springframework.data.jpa.repository.Query("""
            select ua.status as status, count(ua) as total from UserAccount ua
            where ua.userType = :userType group by ua.status
            """)
    List<com.stride.identity.shared.dto.StatusCount> countByStatus(String userType);
}

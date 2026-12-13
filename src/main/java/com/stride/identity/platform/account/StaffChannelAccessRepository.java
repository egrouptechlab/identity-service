package com.stride.identity.platform.account;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Staff channel access, including the back office dashboard. */
public interface StaffChannelAccessRepository extends JpaRepository<StaffChannelAccess, Long> {
    List<StaffChannelAccess> findByUserAccountId(Long userAccountId);
    Optional<StaffChannelAccess> findByUserAccountIdAndChannel(Long userAccountId, String channel);
}

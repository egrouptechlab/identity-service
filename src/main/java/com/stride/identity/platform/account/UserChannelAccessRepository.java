package com.stride.identity.platform.account;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Back-office users' channel access, including the back-office dashboard. */
public interface UserChannelAccessRepository extends JpaRepository<UserChannelAccess, Long> {
    List<UserChannelAccess> findByUserAccountId(Long userAccountId);

    /** Channel access for one page of users, in one query. */
    List<UserChannelAccess> findByUserAccountIdIn(Collection<Long> userAccountIds);

    Optional<UserChannelAccess> findByUserAccountIdAndChannel(Long userAccountId, String channel);
}

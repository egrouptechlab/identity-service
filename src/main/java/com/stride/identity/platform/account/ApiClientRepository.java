package com.stride.identity.platform.account;

import com.stride.identity.shared.dto.StatusCount;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** Spring Data repository for API-client identities. */
public interface ApiClientRepository
        extends
            JpaRepository<ApiClient, Long>,
            JpaSpecificationExecutor<ApiClient> {
    List<ApiClient> findByOrganisationIdAndDeletedFalseOrderByCreatedAtDesc(Long organisationId);
    Optional<ApiClient> findByIdAndOrganisationIdAndDeletedFalse(Long id, Long organisationId);
    Optional<ApiClient> findByClientKeyAndDeletedFalse(String clientKey);

    /**
     * Records a successful token exchange. Only {@code last_used_at} is written, so an exchange
     * running alongside a suspend, revoke or edit can't write back the values it read earlier.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update ApiClient ac set ac.lastUsedAt = :usedAt where ac.id = :id")
    int markUsed(Long id, Instant usedAt);

    /** One organisation's live clients per status, for its client list's totals. */
    @Query("""
            select ac.status as status, count(ac) as total from ApiClient ac
            where ac.organisationId = :organisationId and ac.deleted = false
            group by ac.status
            """)
    List<StatusCount> countByStatus(Long organisationId);
}

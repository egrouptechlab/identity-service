package com.stride.identity.platform.account;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

/** Spring Data repository for API-client identities. */
public interface ApiClientRepository extends JpaRepository<ApiClient, Long>,
        org.springframework.data.jpa.repository.JpaSpecificationExecutor<ApiClient> {
    List<ApiClient> findByOrganisationIdAndDeletedFalseOrderByCreatedAtDesc(Long organisationId);
    Optional<ApiClient> findByIdAndOrganisationIdAndDeletedFalse(Long id, Long organisationId);
    Optional<ApiClient> findByClientIdAndDeletedFalse(String clientId);

    /** One organisation's live clients per status, for its client list's totals. */
    @org.springframework.data.jpa.repository.Query("""
            select ac.status as status, count(ac) as total from ApiClient ac
            where ac.organisationId = :organisationId and ac.deleted = false
            group by ac.status
            """)
    List<com.stride.identity.shared.dto.StatusCount> countByStatus(Long organisationId);
}

package com.stride.identity.platform.account;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

/** Spring Data repository for API-client identities. */
public interface ApiClientRepository extends JpaRepository<ApiClient, Long> {
    List<ApiClient> findByOrganisationIdAndDeletedFalseOrderByCreatedAtDesc(Long organisationId);
    Optional<ApiClient> findByIdAndOrganisationIdAndDeletedFalse(Long id, Long organisationId);
    Optional<ApiClient> findByClientIdAndDeletedFalse(String clientId);
}

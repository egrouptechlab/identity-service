package com.stride.onboarding.auth.repository;
import com.stride.onboarding.auth.model.ApiClient;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ApiClientRepository extends JpaRepository<ApiClient, Long> {
    List<ApiClient> findByOrganisationIdAndDeletedFalseOrderByCreatedAtDesc(Long organisationId);
    Optional<ApiClient> findByIdAndOrganisationIdAndDeletedFalse(Long id, Long organisationId);
    Optional<ApiClient> findByClientIdAndDeletedFalse(String clientId);
}

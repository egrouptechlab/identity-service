package com.stride.onboarding.auth.repository;
import com.stride.onboarding.auth.model.OrganisationUser;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface OrganisationUserRepository extends JpaRepository<OrganisationUser, Long> {
    List<OrganisationUser> findByOrganisationIdAndDeletedFalseOrderById(Long organisationId);
    Optional<OrganisationUser> findByOrganisationIdAndUserAccountIdAndDeletedFalse(Long organisationId, Long userAccountId);
    Optional<OrganisationUser> findByIdAndOrganisationIdAndDeletedFalse(Long id, Long organisationId);
}

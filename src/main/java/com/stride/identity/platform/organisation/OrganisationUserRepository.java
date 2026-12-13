package com.stride.identity.platform.organisation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

/** Loads and persists organisation user memberships. */
public interface OrganisationUserRepository extends JpaRepository<OrganisationUser, Long> {
    List<OrganisationUser> findByOrganisationIdAndDeletedFalseOrderById(Long organisationId);
    Optional<OrganisationUser> findByOrganisationIdAndUserAccountIdAndDeletedFalse(Long organisationId, Long userAccountId);
    Optional<OrganisationUser> findByIdAndOrganisationIdAndDeletedFalse(Long id, Long organisationId);
}

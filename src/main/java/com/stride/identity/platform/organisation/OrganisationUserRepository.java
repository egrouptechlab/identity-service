package com.stride.identity.platform.organisation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

/** Loads and persists organisation user memberships. */
public interface OrganisationUserRepository
        extends
            JpaRepository<OrganisationUser, Long>,
            org.springframework.data.jpa.repository.JpaSpecificationExecutor<OrganisationUser> {
    List<OrganisationUser> findByOrganisationIdAndDeletedFalseOrderById(Long organisationId);

    /** Live users per organisation, for one page of merchants. */
    @org.springframework.data.jpa.repository.Query("""
            select ou.organisationId as organisationId, count(ou) as total from OrganisationUser ou
            where ou.organisationId in :organisationIds and ou.deleted = false
            group by ou.organisationId
            """)
    List<OrganisationCount> countByOrganisationIdIn(java.util.Collection<Long> organisationIds);

    /** One organisation's live users per status, for its user list's totals. */
    @org.springframework.data.jpa.repository.Query("""
            select ou.status as status, count(ou) as total from OrganisationUser ou
            where ou.organisationId = :organisationId and ou.deleted = false
            group by ou.status
            """)
    List<com.stride.identity.shared.dto.StatusCount> countByStatus(Long organisationId);
    Optional<OrganisationUser> findByOrganisationIdAndUserAccountIdAndDeletedFalse(Long organisationId, Long userAccountId);
    Optional<OrganisationUser> findByIdAndOrganisationIdAndDeletedFalse(Long id, Long organisationId);

    /** How many merchants the account currently belongs to. */
    long countByUserAccountIdAndDeletedFalse(Long userAccountId);
}

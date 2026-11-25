package com.stride.onboarding.auth.repository;

import com.stride.onboarding.auth.model.RoleAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface RoleAssignmentRepository extends JpaRepository<RoleAssignment, Long> {

    /**
     * A user's live role assignments: a soft-deleted assignment ({@code role_assignment.is_deleted
     * = 1}) or one whose role was itself soft-deleted ({@code role.is_deleted = 1}) grants nothing,
     * so both are filtered here rather than relying on entity-level restrictions -- a class-level
     * {@code @SQLRestriction} on {@link com.stride.onboarding.auth.model.Role} is not applied
     * through this {@code @ManyToOne} association. The {@code join fetch} also loads {@code role}
     * in this one query instead of one extra SELECT per assignment.
     */
    @Query("select ra from OnboardingRoleAssignment ra join fetch ra.role r where ra.userAccountId = :userAccountId and ra.deleted = false and r.deleted = false")
    List<RoleAssignment> findByUserAccountId(@Param("userAccountId") Long userAccountId);

    @Query("select ra from OnboardingRoleAssignment ra join fetch ra.role r where ra.apiClientId = :apiClientId and ra.organisationId = :organisationId and ra.deleted = false and r.deleted = false")
    List<RoleAssignment> findByApiClientIdAndOrganisationId(Long apiClientId, Long organisationId);

    @Query("select ra from OnboardingRoleAssignment ra join fetch ra.role r where ra.userAccountId = :userAccountId and ra.organisationId = :organisationId and ra.deleted = false and r.deleted = false")
    List<RoleAssignment> findByUserAccountIdAndOrganisationId(Long userAccountId, Long organisationId);
}

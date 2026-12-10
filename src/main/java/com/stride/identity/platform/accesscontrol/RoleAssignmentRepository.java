package com.stride.identity.platform.accesscontrol;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RoleAssignmentRepository extends JpaRepository<RoleAssignment, Long> {

    /** Live assignments for a user. A deleted assignment or role must never grant access. */
    @EntityGraph(attributePaths = "role")
    List<RoleAssignment> findByUserAccountIdAndDeletedFalseAndRole_DeletedFalse(Long userAccountId);

    /** Live assignments for one API client at one merchant. */
    @EntityGraph(attributePaths = "role")
    List<RoleAssignment> findByApiClientIdAndOrganisationIdAndDeletedFalseAndRole_DeletedFalse(Long apiClientId, Long organisationId);

    /** Live assignments for one user at one merchant. */
    @EntityGraph(attributePaths = "role")
    List<RoleAssignment> findByUserAccountIdAndOrganisationIdAndDeletedFalseAndRole_DeletedFalse(Long userAccountId, Long organisationId);
}

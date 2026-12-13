package com.stride.identity.platform.organisation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import java.util.List;
import java.util.Optional;

/** Loads and persists organisation-to-person links. */
public interface OrganisationPersonRepository extends JpaRepository<OrganisationPerson, Long> {
    boolean existsByOrganisationIdAndPerson_IdAndDeletedFalse(Long organisationId, Long personId);

    /** Live links to live people, ordered for stable merchant profile responses. */
    @EntityGraph(attributePaths = "person")
    List<OrganisationPerson> findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(Long organisationId);

    Optional<OrganisationPerson> findByIdAndOrganisationIdAndDeletedFalse(Long id, Long organisationId);
}

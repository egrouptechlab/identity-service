package com.stride.identity.platform.organisation;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

/** Loads and persists organisation product assignments. */
public interface OrganisationProductRepository extends JpaRepository<OrganisationProduct, Long> {

    /** Live product rows for a merchant page. The product is fetched to avoid repeated queries. */
    @EntityGraph(attributePaths = "product")
    List<OrganisationProduct> findByOrganisationIdInAndDeletedFalse(List<Long> organisationIds);

    /** Finds a live product row for one organisation, product code, and role. */
    @EntityGraph(attributePaths = "product")
    Optional<OrganisationProduct> findByOrganisationIdAndProduct_CodeAndProductRoleAndDeletedFalse(
            Long organisationId, String productCode, String productRole);
}

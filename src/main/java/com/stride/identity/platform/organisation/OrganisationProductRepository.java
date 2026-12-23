package com.stride.identity.platform.organisation;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

/** Loads and persists organisation product assignments. */
public interface OrganisationProductRepository extends JpaRepository<OrganisationProduct, Long> {

    /** Live product rows for a merchant page. The product is fetched to avoid repeated queries. */
    @EntityGraph(attributePaths = "product")
    List<OrganisationProduct> findByOrganisationIdInAndDeletedFalse(List<Long> organisationIds);

    /**
     * Finds a live product row for one organisation, product code, and role, and locks it until the
     * transaction ends. The KYB decision loads its row this way, so two decisions on one merchant run
     * one after the other: the second finds the row no longer {@code PENDING} and is refused.
     */
    @EntityGraph(attributePaths = "product")
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<OrganisationProduct> findByOrganisationIdAndProduct_CodeAndProductRoleAndDeletedFalse(Long organisationId, String productCode, String productRole);
}

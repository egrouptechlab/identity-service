package com.egroup.creawmerl.platform.participants.service.participant;

import com.egroup.creawmerl.platform.participants.dto.ParticipantFiltersDto;
import com.egroup.creawmerl.platform.participants.model.Participant;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The registry list's filters as specifications, so the page and each facet count run over the same rows.
 * A facet ignores only its own filter (portal contract, Registry metric cards), so {@code skippedFacet}
 * names the filter to leave out, or is {@code null} for the page itself.
 */
final class ParticipantRegistrySpecifications {

    static final String STATUS_FACET = "status";
    static final String DISABILITY_FACET = "personWithDisability";
    static final String REFUGEE_FACET = "refugee";
    static final Set<String> FACETS = Set.of(STATUS_FACET, DISABILITY_FACET, REFUGEE_FACET);

    private ParticipantRegistrySpecifications() {
    }

    /**
     * Live participants matching {@code filters}, without the {@code hiddenIds} the caller may not see, and in
     * {@code wardIds} when the location filter is set ({@code null} means anywhere).
     */
    static Specification<Participant> matchingFilters(final ParticipantFiltersDto filters, final Set<Integer> hiddenIds,
                                                      final Set<Integer> wardIds, final String skippedFacet) {
        return (root, query, criteria) -> {
            List<Predicate> conditions = new ArrayList<>();
            conditions.add(criteria.isFalse(root.get("deleted")));
            if (!hiddenIds.isEmpty()) conditions.add(criteria.not(root.get("id").in(hiddenIds)));
            if (wardIds != null) conditions.add(wardIds.isEmpty() ? criteria.disjunction() : root.get("wardId").in(wardIds));
            if (filters.getStatus() != null && !STATUS_FACET.equals(skippedFacet)) {
                conditions.add(criteria.equal(root.get("status"), filters.getStatus()));
            }
            if (filters.getPersonWithDisability() != null && !DISABILITY_FACET.equals(skippedFacet)) {
                conditions.add(criteria.equal(root.get("personWithDisability"), filters.getPersonWithDisability()));
            }
            if (filters.getRefugee() != null && !REFUGEE_FACET.equals(skippedFacet)) {
                conditions.add(criteria.equal(root.get("refugee"), filters.getRefugee()));
            }
            if (filters.searchPattern() != null) {
                conditions.add(matchingSearch(root, criteria, filters.searchPattern()));
            }
            return criteria.and(conditions.toArray(Predicate[]::new));
        };
    }

    /** Rows whose {@code facet} field holds {@code value}: a status name, or {@code "true"}/{@code "false"} for a flag. */
    static Specification<Participant> havingFacetValue(final String facet, final String value) {
        return (root, query, criteria) -> switch (facet) {
            case STATUS_FACET -> criteria.equal(root.get("status"), value);
            case DISABILITY_FACET -> criteria.equal(root.get("personWithDisability"), Boolean.parseBoolean(value));
            default -> criteria.equal(root.get("refugee"), Boolean.parseBoolean(value));
        };
    }

    /** The search: names, CREAW ID, ID number or phone containing the pattern. */
    private static Predicate matchingSearch(final Root<Participant> root, final CriteriaBuilder criteria, final String pattern) {
        return criteria.or(
                criteria.like(criteria.lower(root.get("firstName")), pattern),
                criteria.like(criteria.lower(root.get("middleName")), pattern),
                criteria.like(criteria.lower(root.get("lastName")), pattern),
                criteria.like(criteria.lower(root.get("creawId")), pattern),
                criteria.like(criteria.lower(root.get("idNumber")), pattern),
                criteria.like(root.get("phoneNumber"), pattern));
    }
}

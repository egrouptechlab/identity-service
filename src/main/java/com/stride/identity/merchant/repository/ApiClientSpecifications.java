package com.stride.identity.merchant.repository;

import com.stride.identity.merchant.dto.ApiClientListFilter;
import com.stride.identity.shared.util.StatusFilters;
import com.stride.identity.platform.reference.ApiClientStatus;
import com.stride.identity.platform.account.ApiClient;
import com.stride.identity.shared.dto.ListFilter;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.springframework.data.jpa.domain.Specification;

/** {@code GET /merchants/{id}/api-clients} filters on {@code api_client}, by indexed columns only. */
@UtilityClass
public class ApiClientSpecifications {

    public static Specification<ApiClient> forMerchant(long merchantId, ApiClientListFilter filter) {
        return (client, query, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            conditions.add(cb.equal(client.get("organisationId"), merchantId));
            conditions.add(cb.isFalse(client.get("deleted")));
            if (filter.getStatus() != null && !filter.getStatus().isBlank()) {
                conditions.add(StatusFilters.statusEquals(cb, client.get("status"), ApiClientStatus.class, filter.getStatus()));
            }
            if (filter.getEnvironment() != null && !filter.getEnvironment().isBlank()) {
                conditions.add(cb.equal(client.get("environment"), filter.getEnvironment().trim()));
            }
            if (filter.getFrom() != null) conditions.add(cb.greaterThanOrEqualTo(client.get("createdAt"), filter.getFrom()));
            if (filter.getTo() != null) conditions.add(cb.lessThan(client.get("createdAt"), filter.getTo()));
            if (filter.searchPattern() != null) {
                conditions.add(cb.or(
                        cb.like(client.get("name"), filter.searchPattern(), ListFilter.LIKE_ESCAPE),
                        cb.like(client.get("clientKey"), filter.searchPattern(), ListFilter.LIKE_ESCAPE)));
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }
}

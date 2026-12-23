package com.stride.identity.merchant.repository;

import com.stride.identity.merchant.dto.MerchantUserListFilter;
import com.stride.identity.shared.util.StatusFilters;
import com.stride.identity.platform.reference.MerchantUserStatus;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.organisation.OrganisationUser;
import com.stride.identity.shared.dto.ListFilter;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Subquery;
import java.util.ArrayList;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.springframework.data.jpa.domain.Specification;

/** {@code GET /merchants/{id}/users} filters on {@code organisation_user}, by indexed columns only. */
@UtilityClass
public class MerchantUserSpecifications {

    public static Specification<OrganisationUser> forMerchant(long merchantId, MerchantUserListFilter filter) {
        return (link, query, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            conditions.add(cb.equal(link.get("organisationId"), merchantId));
            conditions.add(cb.isFalse(link.get("deleted")));
            if (filter.getStatus() != null && !filter.getStatus().isBlank()) {
                conditions.add(StatusFilters.statusEquals(cb, link.get("status"), MerchantUserStatus.class, filter.getStatus()));
            }
            if (filter.getFrom() != null) conditions.add(cb.greaterThanOrEqualTo(link.get("createdAt"), filter.getFrom()));
            if (filter.getTo() != null) conditions.add(cb.lessThan(link.get("createdAt"), filter.getTo()));
            if (filter.searchPattern() != null) {
                Subquery<Long> accounts = query.subquery(Long.class);
                var account = accounts.from(UserAccount.class);
                accounts.select(account.get("id"))
                        .where(cb.like(account.get("username"), filter.searchPattern(), ListFilter.LIKE_ESCAPE));
                conditions.add(link.get("userAccountId").in(accounts));
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }
}

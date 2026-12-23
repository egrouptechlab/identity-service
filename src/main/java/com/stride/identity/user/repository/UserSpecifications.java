package com.stride.identity.user.repository;

import com.stride.identity.platform.account.AccountCodes;
import com.stride.identity.shared.util.StatusFilters;
import com.stride.identity.platform.reference.AccountStatus;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.shared.dto.ListFilter;
import com.stride.identity.user.dto.UserListFilter;
import jakarta.persistence.criteria.Predicate;
import lombok.experimental.UtilityClass;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

/** {@code GET /users} filters on {@code user_account}, back-office users only. */
@UtilityClass
public class UserSpecifications {

    public static Specification<UserAccount> backOfficeUsersMatching(UserListFilter filter) {
        return (account, query, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            conditions.add(cb.equal(account.get("userType"), AccountCodes.BACK_OFFICE_USER_TYPE));

            if (filter.getStatus() != null && !filter.getStatus().isBlank()) {
                conditions.add(StatusFilters.statusEquals(cb, account.get("status"), AccountStatus.class, filter.getStatus()));
            }
            if (filter.getFrom() != null) {
                conditions.add(cb.greaterThanOrEqualTo(account.get("createdAt"), filter.getFrom()));
            }
            if (filter.getTo() != null) {
                conditions.add(cb.lessThan(account.get("createdAt"), filter.getTo()));
            }
            if (filter.searchPattern() != null) {
                conditions.add(cb.like(account.get("username"), filter.searchPattern(), ListFilter.LIKE_ESCAPE));
            }

            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }
}

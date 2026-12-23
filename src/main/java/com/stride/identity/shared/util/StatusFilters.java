package com.stride.identity.shared.util;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import java.util.Arrays;
import lombok.experimental.UtilityClass;

/**
 * Turns a list's {@code status} query parameter into a condition on an enum status column. A value
 * that is not one of the entity's statuses matches no row, as it did when statuses were strings.
 */
@UtilityClass
public class StatusFilters {

    public static <E extends Enum<E>> Predicate statusEquals(CriteriaBuilder cb, Expression<E> status, Class<E> type, String value) {
        String wanted = value.trim();
        return Arrays.stream(type.getEnumConstants())
                .filter(constant -> constant.name().equals(wanted))
                .findFirst()
                .map(constant -> cb.equal(status, constant))
                .orElseGet(cb::disjunction);
    }
}

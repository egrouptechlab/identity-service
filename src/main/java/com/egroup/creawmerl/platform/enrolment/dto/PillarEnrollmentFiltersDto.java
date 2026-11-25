package com.egroup.creawmerl.platform.enrolment.dto;

import com.egroup.creawmerl.platform.enrolment.model.EnrollmentStatus;
import com.egroup.creawmerl.shared.dto.FiltersDto;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Filters for the pillar enrolment register ({@code GET /pillars/:pillar/enrolments}): the shared
 * paging/search/record-status, plus {@code enrollmentStatus}, {@code currentStageCode},
 * {@code latestRiskLevel} (VAWG only — a pillar without risk levels matches nothing),
 * {@code facet} ({@code enrollmentStatus} or {@code currentStageCode}, one at a time) and
 * {@code sort} ({@code field:asc|desc}, comma-separated for multiple).
 */
@Getter
@Setter
public class PillarEnrollmentFiltersDto extends FiltersDto {

    public static final String ENROLLMENT_STATUS_FACET = "enrollmentStatus";
    public static final String CURRENT_STAGE_FACET = "currentStageCode";

    private static final Set<String> SORTABLE = Set.of("enrolledAt", "lastActivityAt", "enrollmentStatus", "id");

    private EnrollmentStatus enrollmentStatus;
    private String currentStageCode;
    private String latestRiskLevel;
    private String facet;
    private String sort;

    @Override
    public Pageable toPageable() {
        if (sort == null || sort.isBlank()) {
            return PageRequest.of(getPage() - 1, getPageSize(), Sort.by("id"));
        }
        List<Sort.Order> orders = new ArrayList<>();
        for (String part : sort.split(",")) {
            String[] components = part.trim().split(":", -1);
            if (components.length != 2 || !SORTABLE.contains(components[0])) throw invalidSort();
            Sort.Direction direction;
            try {
                direction = Sort.Direction.fromString(components[1]);
            } catch (IllegalArgumentException exception) {
                throw invalidSort();
            }
            orders.add(new Sort.Order(direction, components[0]));
        }
        if (orders.stream().noneMatch(order -> "id".equals(order.getProperty()))) {
            orders.add(Sort.Order.asc("id"));
        }
        return PageRequest.of(getPage() - 1, getPageSize(), Sort.by(orders));
    }

    /** The requested risk levels as upper-case tokens (the pillar module validates and interprets them); {@code null} when none were sent. */
    public Set<String> riskLevels() {
        if (latestRiskLevel == null || latestRiskLevel.isBlank()) return null;
        Set<String> levels = new HashSet<>();
        for (String level : latestRiskLevel.split(",")) {
            levels.add(level.trim().toUpperCase(Locale.ROOT));
        }
        return levels;
    }

    private static ValidationException invalidSort() {
        return ValidationException.field("sort", UserMessages.NOT_AN_ALLOWED_VALUE);
    }
}

package com.egroup.creawmerl.platform.projects.dto;

import java.beans.ConstructorProperties;

import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.dto.FiltersDto;
import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class ProjectFiltersDto extends FiltersDto {

    @Min(1)
    private Integer pillarId;

    private String sort = "startDate:desc";

    @ConstructorProperties({"page", "pageSize", "search", "status", "pillarId", "sort"})
    public ProjectFiltersDto(
            final Integer page,
            final Integer pageSize,
            final String search,
            final String status,
            final Integer pillarId,
            final String sort) {
        super(page, pageSize, search, status);
        this.pillarId = pillarId;
        this.sort = normalizeSort(sort);
    }

    public Pageable toPageable() {
        List<Sort.Order> orders = new ArrayList<>();
        for (String part : sort.split(",")) {
            String[] components = part.trim().split(":", -1);
            if (components.length != 2) throw invalidSort();
            String property = propertyName(components[0]);
            Sort.Direction direction;
            try {
                direction = Sort.Direction.fromString(components[1]);
            } catch (IllegalArgumentException exception) {
                throw invalidSort();
            }
            orders.add(new Sort.Order(direction, property));
        }
        if (orders.stream().noneMatch(order -> "id".equals(order.getProperty()))) {
            orders.add(Sort.Order.asc("id"));
        }
        return PageRequest.of(getPage() - 1, getPageSize(), Sort.by(orders));
    }

    private static String normalizeSort(final String sort) {
        return sort == null || sort.isBlank() ? "startDate:desc" : sort.trim();
    }

    private static String propertyName(final String field) {
        return switch (field) {
            case "id" -> "id";
            case "name" -> "name";
            case "pillarId" -> "pillarId";
            case "donorId" -> "donorId";
            case "startDate" -> "startDate";
            case "endDate" -> "endDate";
            case "status" -> "status";
            case "createdAt" -> "createdAt";
            case "updatedAt" -> "updatedAt";
            default -> throw invalidSort();
        };
    }

    private static ValidationException invalidSort() {
        return ValidationException.field("sort", UserMessages.NOT_AN_ALLOWED_VALUE);
    }
}

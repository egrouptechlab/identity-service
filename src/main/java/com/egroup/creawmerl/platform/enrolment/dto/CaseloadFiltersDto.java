package com.egroup.creawmerl.platform.enrolment.dto;

import com.egroup.creawmerl.platform.enrolment.model.EnrollmentStatus;
import com.egroup.creawmerl.shared.dto.PagedFiltersDto;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * The filters of the field app's caseload ({@code GET /field/pillars/:pillar/enrolments}): paging, the
 * pillar {@code status} and a {@code search} on the participant's name or CREAW ID. Most recent activity first.
 */
@Getter
@Setter
public class CaseloadFiltersDto extends PagedFiltersDto {

    private EnrollmentStatus status;

    /** The Spring Data page: 0-based, latest activity first, then the newest enrolment. */
    public Pageable toPageable() {
        return PageRequest.of(getPage() - 1, getPageSize(), Sort.by(Sort.Order.desc("lastActivityAt"), Sort.Order.desc("id")));
    }

}

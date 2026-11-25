package com.egroup.creawmerl.platform.enrolment.dto;

import com.egroup.creawmerl.platform.enrolment.model.StageEventStatus;
import com.egroup.creawmerl.shared.dto.PagedFiltersDto;
import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

/**
 * The filters of the field submissions review list ({@code GET /field-submissions}): paging, the
 * {@code pillarId}, the review's {@code stageEventStatus}, and {@code facet=stageEventStatus} for the counts.
 */
@Getter
@Setter
public class FieldSubmissionFiltersDto extends PagedFiltersDto {

    /** The one facet the list counts. */
    public static final String STATUS_FACET = "stageEventStatus";

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private Integer pillarId;

    private StageEventStatus stageEventStatus;
    private String facet;

}

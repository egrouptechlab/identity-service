package com.egroup.creawmerl.platform.feedback.dto;

import com.egroup.creawmerl.platform.feedback.model.FeedbackChannel;
import com.egroup.creawmerl.platform.feedback.model.FeedbackType;
import com.egroup.creawmerl.platform.feedback.model.FollowUpStatus;
import com.egroup.creawmerl.platform.feedback.model.IdentifiedBy;
import com.egroup.creawmerl.shared.dto.PagedFiltersDto;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * The filters of the feedback list ({@code GET /feedback}). {@code search} matches a reference exactly;
 * {@code from} and {@code to} are dates in Africa/Nairobi, both included; {@code facet=followUpStatus}
 * adds the follow-up counts.
 */
@Getter
@Setter
public class FeedbackFiltersDto extends PagedFiltersDto {

    /** The one facet the list counts. */
    public static final String FOLLOW_UP_STATUS_FACET = "followUpStatus";

    private FeedbackType type;
    private FeedbackChannel channel;
    @Positive
    private Integer pillarId;
    private FollowUpStatus followUpStatus;
    private boolean assignedToMe;
    @Positive
    private Integer partnerInstitutionId;
    @Positive
    private Integer countyId;
    private IdentifiedBy identifiedBy;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate from;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate to;
    private String facet;
}

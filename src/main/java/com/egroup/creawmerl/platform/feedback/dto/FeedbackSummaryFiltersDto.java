package com.egroup.creawmerl.platform.feedback.dto;

import com.egroup.creawmerl.platform.feedback.model.FeedbackChannel;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** The filters of {@code GET /feedback/summary}: a date range (default the current quarter), a pillar, a channel. */
@Getter
@Setter
public class FeedbackSummaryFiltersDto {

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate from;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate to;
    @Positive
    private Integer pillarId;
    private FeedbackChannel channel;
}

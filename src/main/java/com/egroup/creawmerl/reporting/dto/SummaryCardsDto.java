package com.egroup.creawmerl.reporting.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

/** The pillar's headline cards; a card the pillar doesn't have is left out. */
@JsonInclude(JsonInclude.Include.NON_NULL)
@Getter
@Builder
public class SummaryCardsDto {
    private final VawgCardDto vawg;
    private final SessionsCardDto sessions;
    private final CurriculumCardDto curriculum;
    private final TraineesCardDto trainees;
}

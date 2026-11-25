package com.egroup.creawmerl.pillars.wros.dto;

import java.util.List;

public record AssessmentFormOptionsDto(List<AssessmentOrganisationOptionDto> organisations,
                                       List<AssessmentInstrumentOptionDto> instruments) {
}

package com.egroup.creawmerl.pillars.wros.dto;

import java.util.List;

public record AssessmentInstrumentOptionDto(int id, String name, List<AssessmentCriterionOptionDto> criteria) {
}

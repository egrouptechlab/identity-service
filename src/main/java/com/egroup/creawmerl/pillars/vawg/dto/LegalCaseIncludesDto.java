package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

/** The related lists a legal case read adds when asked for; a list not asked for stays {@code null}. */
@Getter
@Builder
public class LegalCaseIncludesDto {

    /** Nothing included: what lists and writes return. */
    public static final LegalCaseIncludesDto NONE = LegalCaseIncludesDto.builder().build();

    private final List<DocumentResponseDto> documents;
    private final List<CounsellingSessionResponseDto> counselling;
    private final List<CourtSessionResponseDto> courtSessions;
    private final List<MediationSessionResponseDto> mediation;
}

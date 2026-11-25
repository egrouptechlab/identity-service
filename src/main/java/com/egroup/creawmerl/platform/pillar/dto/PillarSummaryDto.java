package com.egroup.creawmerl.platform.pillar.dto;

import com.egroup.creawmerl.platform.pillar.model.StageDisplay;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;
/** A pillar as other modules read it: what {@code /references} shows of each pillar. */
@Builder
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
public class PillarSummaryDto {

    private final Integer id;

    private final String code;

    private final String name;

    private final boolean active;

    private final StageDisplay stageDisplay;

    private final String servicePathList;
}

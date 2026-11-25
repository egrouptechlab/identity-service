package com.egroup.creawmerl.platform.reference.dto;

import com.egroup.creawmerl.platform.pillar.model.StageDisplay;
import com.egroup.creawmerl.platform.pipeline.dto.StageResponseDto;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;

import java.util.List;

/** A pillar in {@code /references}; {@code field} pillars have an active field pipeline and carry its stages. */
@Builder
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
public class ReferencePillarResponseDto {

    private final Integer id;

    private final String code;

    private final String name;

    private final boolean active;

    private final boolean field;

    private final StageDisplay stageDisplay;

    private final String servicePathList;

    private final List<StageResponseDto> stages;
}

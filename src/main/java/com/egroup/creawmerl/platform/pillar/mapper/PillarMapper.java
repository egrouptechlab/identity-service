package com.egroup.creawmerl.platform.pillar.mapper;

import com.egroup.creawmerl.platform.pillar.dto.PillarResponseDto;
import com.egroup.creawmerl.platform.pillar.dto.PillarSummaryDto;
import com.egroup.creawmerl.platform.pillar.model.Pillar;
import com.egroup.creawmerl.platform.usermanagement.dto.PillarOptionResponseDto;
import org.springframework.stereotype.Component;

/** Shapes a {@code Pillar} as its API row, the summary other modules read, and a role-assignment scope option. */
@Component
public class PillarMapper {

    public PillarResponseDto toDto(final Pillar pillar, final String leadUserName) {
        return PillarResponseDto.builder()
                .id(pillar.getId())
                .createdAt(pillar.getCreatedAt())
                .updatedAt(pillar.getUpdatedAt())
                .status(pillar.getStatus())
                .statusDescription(pillar.getStatusDescription())
                .deleted(pillar.isDeleted())
                .code(pillar.getCode())
                .name(pillar.getName())
                .focusDescription(pillar.getFocusDescription())
                .leadUserId(pillar.getLeadUserId())
                .leadUserName(leadUserName)
                .stageDisplay(pillar.getStageDisplay())
                .servicePathList(pillar.getServicePathList())
                .build();
    }

    public PillarSummaryDto toSummaryDto(final Pillar pillar) {
        return PillarSummaryDto.builder()
                .id(pillar.getId())
                .code(pillar.getCode())
                .name(pillar.getName())
                .active(pillar.isActive())
                .stageDisplay(pillar.getStageDisplay())
                .servicePathList(pillar.getServicePathList())
                .build();
    }

    /** A pillar as a choice in the role-assignment scope picker. */
    public PillarOptionResponseDto toOptionDto(final Pillar pillar) {
        return new PillarOptionResponseDto(pillar.getId(), pillar.getName(), pillar.getCode());
    }
}

package com.egroup.creawmerl.platform.reference.mapper;

import com.egroup.creawmerl.platform.pillar.dto.PillarSummaryDto;
import com.egroup.creawmerl.platform.pipeline.dto.StageResponseDto;
import com.egroup.creawmerl.shared.config.ConfigListItem;
import com.egroup.creawmerl.platform.reference.dto.ReferencePillarResponseDto;
import com.egroup.creawmerl.shared.dto.ReferenceListItemResponseDto;
import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.platform.usermanagement.dto.RoleResponseDto;
import com.egroup.creawmerl.pillars.vawg.model.CaseType;
import com.egroup.creawmerl.pillars.wee.model.BusinessSector;
import org.springframework.stereotype.Component;

import java.util.List;

/** The parts of {@code /references} this module shapes itself: the pillars with their stages, and the options from roles, enums and config lists. */
@Component
public class ReferenceListMapper {

    /** A pillar in {@code /references}; {@code stages} is {@code null} for a pillar with no field pipeline. */
    public ReferencePillarResponseDto toPillarDto(final PillarSummaryDto pillar, final List<StageResponseDto> stages) {
        return ReferencePillarResponseDto.builder()
                .id(pillar.getId())
                .code(pillar.getCode())
                .name(pillar.getName())
                .active(pillar.isActive())
                .field(stages != null)
                .stageDisplay(pillar.getStageDisplay())
                .servicePathList(pillar.getServicePathList())
                .stages(stages == null ? List.of() : stages)
                .build();
    }

    /** A {@code CASE_TYPE} option under the VAWG pillar; {@code defaultRoute} is the upper-case name, like every code here. */
    public ReferenceListItemResponseDto toListItemDto(final CaseType caseType, final int order) {
        return ReferenceListItemResponseDto.builder()
                .code(caseType.name())
                .label(caseType.getLabel())
                .order(order)
                .parentCode(CaseType.PILLAR_CODE)
                .requiresP3Prc(caseType.isRequiresP3PrcForms())
                .defaultRoute(caseType.getDefaultRoute().name())
                .active(true)
                .build();
    }

    /** A {@code BUSINESS_SECTOR} option. */
    public ReferenceListItemResponseDto toListItemDto(final BusinessSector sector, final int order) {
        return ReferenceListItemResponseDto.builder()
                .code(sector.name())
                .label(sector.getLabel())
                .order(order)
                .active(true)
                .build();
    }

    /** An option from a plain labelled enum, such as {@code GENDER}: its name as the code, and its label. */
    public ReferenceListItemResponseDto toListItemDto(final String code, final String label, final int order) {
        return ReferenceListItemResponseDto.builder()
                .code(code)
                .label(label)
                .order(order)
                .active(true)
                .build();
    }

    /** A {@code USER_ROLE} option. */
    public ReferenceListItemResponseDto toListItemDto(final RoleResponseDto role, final int order) {
        return ReferenceListItemResponseDto.builder()
                .id(role.getId())
                .code(role.getCode())
                .label(role.getName())
                .order(order)
                .active(!role.isDeleted() && RecordStatus.ACTIVE.name().equals(role.getStatus()))
                .build();
    }

    /** An option of a config list, as configured. */
    public ReferenceListItemResponseDto toListItemDto(final ConfigListItem item) {
        return ReferenceListItemResponseDto.builder()
                .code(item.code())
                .label(item.label())
                .order(item.order())
                .active(item.active())
                .parentCode(item.parentCode())
                .build();
    }
}

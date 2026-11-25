package com.egroup.creawmerl.platform.location.mapper;

import com.egroup.creawmerl.platform.location.dto.CountyNodeResponseDto;
import com.egroup.creawmerl.platform.location.dto.CountyResponseDto;
import com.egroup.creawmerl.platform.location.dto.SubCountyNodeResponseDto;
import com.egroup.creawmerl.platform.location.model.County;
import org.springframework.stereotype.Component;

import java.util.List;

/** Converts a county to its list DTO and to its node in the {@code /references} location tree. */
@Component
public class CountyMapper {

    public CountyResponseDto toDto(final County county) {
        return CountyResponseDto.builder()
                .id(county.getId())
                .createdAt(county.getCreatedAt())
                .updatedAt(county.getUpdatedAt())
                .status(county.getStatus())
                .statusDescription(county.getStatusDescription())
                .deleted(county.isDeleted())
                .name(county.getName())
                .build();
    }

    public CountyNodeResponseDto toNodeDto(final County county, final List<SubCountyNodeResponseDto> subCounties) {
        return new CountyNodeResponseDto(county.getId(), county.getName(), county.isActive(), subCounties);
    }
}

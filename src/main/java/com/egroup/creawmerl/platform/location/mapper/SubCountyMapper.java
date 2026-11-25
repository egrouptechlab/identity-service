package com.egroup.creawmerl.platform.location.mapper;

import com.egroup.creawmerl.platform.location.dto.SubCountyNodeResponseDto;
import com.egroup.creawmerl.platform.location.dto.SubCountyResponseDto;
import com.egroup.creawmerl.platform.location.dto.WardNodeResponseDto;
import com.egroup.creawmerl.platform.location.model.SubCounty;
import org.springframework.stereotype.Component;

import java.util.List;

/** Converts a sub-county to its list DTO and to its node in the {@code /references} location tree. */
@Component
public class SubCountyMapper {

    public SubCountyResponseDto toDto(final SubCounty subCounty, final String countyName) {
        return SubCountyResponseDto.builder()
                .id(subCounty.getId())
                .createdAt(subCounty.getCreatedAt())
                .updatedAt(subCounty.getUpdatedAt())
                .status(subCounty.getStatus())
                .statusDescription(subCounty.getStatusDescription())
                .deleted(subCounty.isDeleted())
                .countyId(subCounty.getCountyId())
                .countyName(countyName)
                .name(subCounty.getName())
                .build();
    }

    public SubCountyNodeResponseDto toNodeDto(final SubCounty subCounty, final List<WardNodeResponseDto> wards) {
        return new SubCountyNodeResponseDto(subCounty.getId(), subCounty.getName(), subCounty.isActive(), wards);
    }
}

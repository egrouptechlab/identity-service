package com.egroup.creawmerl.platform.location.mapper;

import com.egroup.creawmerl.platform.location.dto.WardNodeResponseDto;
import com.egroup.creawmerl.platform.location.dto.WardResponseDto;
import com.egroup.creawmerl.platform.location.model.County;
import com.egroup.creawmerl.platform.location.model.SubCounty;
import com.egroup.creawmerl.platform.location.model.Ward;
import org.springframework.stereotype.Component;

/** Converts a ward to its list DTO and to its node in the {@code /references} location tree. */
@Component
public class WardMapper {

    /** {@code subCounty} and {@code county} are the ward's own, retired or not; {@code null} only if missing. */
    public WardResponseDto toDto(final Ward ward, final SubCounty subCounty, final County county) {
        return WardResponseDto.builder()
                .id(ward.getId())
                .createdAt(ward.getCreatedAt())
                .updatedAt(ward.getUpdatedAt())
                .status(ward.getStatus())
                .statusDescription(ward.getStatusDescription())
                .deleted(ward.isDeleted())
                .subCountyId(ward.getSubCountyId())
                .subCountyName(subCounty == null ? null : subCounty.getName())
                .countyId(subCounty == null ? null : subCounty.getCountyId())
                .countyName(county == null ? null : county.getName())
                .name(ward.getName())
                .build();
    }

    public WardNodeResponseDto toNodeDto(final Ward ward) {
        return new WardNodeResponseDto(ward.getId(), ward.getName(), ward.isActive());
    }
}

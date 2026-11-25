package com.egroup.creawmerl.platform.projects.mapper;

import com.egroup.creawmerl.platform.projects.dto.DonorResponseDto;
import com.egroup.creawmerl.platform.projects.model.Donor;
import com.egroup.creawmerl.shared.dto.ReferenceListItemResponseDto;
import org.springframework.stereotype.Component;

/** Shapes a {@code Donor} as its API row and as a {@code /references} option. */
@Component
public class DonorMapper {

    public DonorResponseDto toDto(final Donor donor) {
        return DonorResponseDto.builder()
                .id(donor.getId())
                .createdAt(donor.getCreatedAt())
                .updatedAt(donor.getUpdatedAt())
                .status(donor.getStatus())
                .statusDescription(donor.getStatusDescription())
                .deleted(donor.isDeleted())
                .name(donor.getName())
                .notes(donor.getNotes())
                .build();
    }

    /** A {@code DONOR} option; donors have no code. */
    public ReferenceListItemResponseDto toListItemDto(final Donor donor, final int order) {
        return ReferenceListItemResponseDto.builder()
                .id(donor.getId())
                .label(donor.getName())
                .order(order)
                .active(donor.isActive())
                .build();
    }
}

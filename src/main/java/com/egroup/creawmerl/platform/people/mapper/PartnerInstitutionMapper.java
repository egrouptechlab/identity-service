package com.egroup.creawmerl.platform.people.mapper;

import com.egroup.creawmerl.platform.people.dto.FacilityOptionDto;
import com.egroup.creawmerl.platform.people.dto.PartnerInstitutionResponseDto;
import com.egroup.creawmerl.platform.people.model.PartnerInstitution;
import com.egroup.creawmerl.shared.dto.ReferenceListItemResponseDto;
import org.springframework.stereotype.Component;


/** Shapes a {@code PartnerInstitution} as its API row and as a {@code /references} option. */
@Component
public class PartnerInstitutionMapper {

    public PartnerInstitutionResponseDto toDto(final PartnerInstitution institution, final String countyName) {
        return PartnerInstitutionResponseDto.builder()
                .id(institution.getId())
                .createdAt(institution.getCreatedAt())
                .updatedAt(institution.getUpdatedAt())
                .status(institution.getStatus())
                .statusDescription(institution.getStatusDescription())
                .deleted(institution.isDeleted())
                .name(institution.getName())
                .institutionType(institution.getInstitutionType())
                .countyId(institution.getCountyId())
                .countyName(countyName)
                .contactDetails(institution.getContactDetails())
                .build();
    }

    /** A {@code PARTNER_INSTITUTION} option; institutions have no code, and contact details stay out. */
    public ReferenceListItemResponseDto toListItemDto(final PartnerInstitution institution, final int order) {
        return ReferenceListItemResponseDto.builder()
                .id(institution.getId())
                .label(institution.getName())
                .order(order)
                .institutionType(institution.getInstitutionType())
                .countyId(institution.getCountyId())
                .active(institution.isActive())
                .build();
    }

    /** A facility for the channels' rating flow; contact details stay out. */
    public FacilityOptionDto toFacilityDto(final PartnerInstitution institution) {
        return new FacilityOptionDto(institution.getId(), institution.getName(), institution.getCountyId(), institution.getInstitutionType());
    }
}

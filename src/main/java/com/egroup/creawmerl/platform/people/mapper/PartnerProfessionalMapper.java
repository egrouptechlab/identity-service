package com.egroup.creawmerl.platform.people.mapper;

import com.egroup.creawmerl.platform.people.dto.PartnerProfessionalResponseDto;
import com.egroup.creawmerl.platform.people.model.PartnerProfessional;
import org.springframework.stereotype.Component;

import java.util.List;

/** Shapes a {@code PartnerProfessional} as its API row; the institution name and service codes come from the caller. */
@Component
public class PartnerProfessionalMapper {

    public PartnerProfessionalResponseDto toDto(final PartnerProfessional professional, final String institutionName, final List<String> serviceCodes) {
        return PartnerProfessionalResponseDto.builder()
                .id(professional.getId())
                .createdAt(professional.getCreatedAt())
                .updatedAt(professional.getUpdatedAt())
                .status(professional.getStatus())
                .statusDescription(professional.getStatusDescription())
                .deleted(professional.isDeleted())
                .firstName(professional.getFirstName())
                .middleName(professional.getMiddleName())
                .lastName(professional.getLastName())
                .professionType(professional.getProfessionType())
                .serviceDescription(professional.getServiceDescription())
                .affiliatedInstitutionId(professional.getAffiliatedInstitutionId())
                .affiliatedInstitutionName(institutionName)
                .phoneNumber(professional.getPhoneNumber())
                .email(professional.getEmail())
                .notes(professional.getNotes())
                .organisationName(professional.getOrganisationName())
                .title(professional.getTitle())
                .countyId(professional.getCountyId())
                .serviceCodes(serviceCodes)
                .build();
    }
}

package com.egroup.creawmerl.platform.participants.mapper;

import com.egroup.creawmerl.platform.location.dto.WardPlaceDto;
import com.egroup.creawmerl.platform.participants.dto.CreateOrganisationDto;
import com.egroup.creawmerl.platform.participants.dto.OrganisationResponseDto;
import com.egroup.creawmerl.platform.participants.dto.UpdateOrganisationDto;
import com.egroup.creawmerl.platform.participants.model.Organisation;
import org.springframework.stereotype.Component;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/** Converts between organisation requests, the {@code organisation} entity and the row the portal shows. */
@Component
public class OrganisationMapper {

    public Organisation toNewOrganisation(final CreateOrganisationDto dto) {
        Organisation organisation = new Organisation();
        organisation.setName(dto.getName().trim());
        organisation.setLegalForm(dto.getLegalForm());
        organisation.setRegistrationNumber(trimToNull(dto.getRegistrationNumber()));
        organisation.setWardId(dto.getWardId());
        organisation.setAddress(trimToNull(dto.getAddress()));
        organisation.setBoardSize(dto.getBoardSize());
        organisation.setBoardWomenCount(dto.getBoardWomenCount());
        organisation.setBoardYouthCount(dto.getBoardYouthCount());
        organisation.setHasBankAccount(dto.getHasBankAccount());
        organisation.setFinancialMgmtNotes(trimToNull(dto.getFinancialMgmtNotes()));
        return organisation;
    }

    /** Copies the fields a change sends, except the ward and the status, which the service checks first. */
    public void applyChanges(final Organisation organisation, final UpdateOrganisationDto dto) {
        if (dto.getName() != null) organisation.setName(dto.getName().trim());
        if (dto.getLegalForm() != null) organisation.setLegalForm(dto.getLegalForm());
        if (dto.getRegistrationNumber() != null) organisation.setRegistrationNumber(trimToNull(dto.getRegistrationNumber()));
        if (dto.getAddress() != null) organisation.setAddress(trimToNull(dto.getAddress()));
        if (dto.getBoardSize() != null) organisation.setBoardSize(dto.getBoardSize());
        if (dto.getBoardWomenCount() != null) organisation.setBoardWomenCount(dto.getBoardWomenCount());
        if (dto.getBoardYouthCount() != null) organisation.setBoardYouthCount(dto.getBoardYouthCount());
        if (dto.getHasBankAccount() != null) organisation.setHasBankAccount(dto.getHasBankAccount());
        if (dto.getFinancialMgmtNotes() != null) organisation.setFinancialMgmtNotes(trimToNull(dto.getFinancialMgmtNotes()));
    }

    /** {@code place} is the organisation's ward and county, or {@code null} without a ward. */
    public OrganisationResponseDto toResponseDto(final Organisation organisation, final WardPlaceDto place) {
        return OrganisationResponseDto.builder()
                .id(organisation.getId())
                .createdAt(organisation.getCreatedAt())
                .updatedAt(organisation.getUpdatedAt())
                .status(organisation.getStatus())
                .statusDescription(organisation.getStatusDescription())
                .deleted(organisation.isDeleted())
                .name(organisation.getName())
                .legalForm(organisation.getLegalForm())
                .registrationNumber(organisation.getRegistrationNumber())
                .wardId(organisation.getWardId())
                .wardName(place == null ? null : place.wardName())
                .countyId(place == null ? null : place.countyId())
                .countyName(place == null ? null : place.countyName())
                .address(organisation.getAddress())
                .boardSize(organisation.getBoardSize())
                .boardWomenCount(organisation.getBoardWomenCount())
                .boardYouthCount(organisation.getBoardYouthCount())
                .hasBankAccount(organisation.getHasBankAccount())
                .financialMgmtNotes(organisation.getFinancialMgmtNotes())
                .dueDiligenceStatus(organisation.getDueDiligenceStatus())
                .dueDiligenceDate(organisation.getDueDiligenceDate())
                .build();
    }
}

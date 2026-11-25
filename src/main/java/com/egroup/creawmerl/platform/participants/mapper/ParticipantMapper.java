package com.egroup.creawmerl.platform.participants.mapper;

import com.egroup.creawmerl.platform.location.dto.WardPlaceDto;
import com.egroup.creawmerl.platform.participants.dto.CreateParticipantDto;
import com.egroup.creawmerl.platform.participants.dto.DuplicateMatchDto;
import com.egroup.creawmerl.platform.participants.dto.FieldParticipantResponseDto;
import com.egroup.creawmerl.platform.participants.dto.ParticipantEnrolmentDto;
import com.egroup.creawmerl.platform.participants.dto.ParticipantResponseDto;
import com.egroup.creawmerl.platform.participants.dto.ParticipantSummaryDto;
import com.egroup.creawmerl.platform.participants.dto.RegisterParticipantDto;
import com.egroup.creawmerl.platform.participants.dto.UpdateParticipantDto;
import com.egroup.creawmerl.platform.participants.model.Participant;
import com.egroup.creawmerl.shared.util.Masking;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/**
 * Converts between participant requests, the {@code participant} entity and the responses of both
 * channels. Every response masks the phone and ID number: nobody reads them in full.
 */
@Component
public class ParticipantMapper {

    /** A new participant from a portal registration; consent given on the portal is captured now. */
    public Participant toNewParticipant(final CreateParticipantDto dto, final Instant now) {
        Participant participant = new Participant();
        participant.setFirstName(dto.getFirstName().trim());
        participant.setMiddleName(trimToNull(dto.getMiddleName()));
        participant.setLastName(dto.getLastName().trim());
        participant.setIdNumberType(dto.getIdNumberType());
        participant.setIdNumber(trimToNull(dto.getIdNumber()));
        participant.setDateOfBirth(dto.getDateOfBirth());
        participant.setAgeBracket(dto.getAgeBracket());
        participant.setGender(dto.getGender());
        participant.setPhoneNumber(trimToNull(dto.getPhoneNumber()));
        participant.setWardId(dto.getWardId());
        participant.setConsentGiven(Boolean.TRUE.equals(dto.getConsentGiven()));
        participant.setConsentCapturedAt(participant.isConsentGiven() ? now : null);
        participant.setRemarks(trimToNull(dto.getRemarks()));
        participant.setPersonWithDisability(Boolean.TRUE.equals(dto.getPersonWithDisability()));
        participant.setRefugee(Boolean.TRUE.equals(dto.getRefugee()));
        participant.setRegisteredAt(now);
        return participant;
    }

    /** A new participant from a field registration, with the app's {@code clientId} and consent time. */
    public Participant toNewParticipant(final RegisterParticipantDto dto) {
        Participant participant = new Participant();
        participant.setSyncRef(dto.getClientId().toString());
        participant.setFirstName(dto.getFirstName().trim());
        participant.setMiddleName(trimToNull(dto.getMiddleName()));
        participant.setLastName(dto.getLastName().trim());
        participant.setGender(dto.getGender());
        participant.setDateOfBirth(dto.getDateOfBirth());
        participant.setAgeBracket(dto.getAgeBracket());
        participant.setIdNumberType(dto.getIdType());
        participant.setIdNumber(trimToNull(dto.getIdNumber()));
        participant.setPhoneNumber(trimToNull(dto.getPhone()));
        participant.setWardId(dto.getWardId());
        participant.setPersonWithDisability(Boolean.TRUE.equals(dto.getDisability()));
        participant.setRefugee(Boolean.TRUE.equals(dto.getRefugee()));
        participant.setRemarks(trimToNull(dto.getRemarks()));
        participant.setConsentGiven(true);
        participant.setConsentCapturedAt(dto.getConsent().capturedAt() != null ? dto.getConsent().capturedAt() : dto.getRegisteredAt());
        participant.setRegisteredAt(dto.getRegisteredAt());
        return participant;
    }

    /** Copies the everyday fields a correction sends: names, phone, remarks and consent. */
    public void applyEverydayChanges(final Participant participant, final UpdateParticipantDto dto) {
        if (dto.getFirstName() != null) participant.setFirstName(dto.getFirstName().trim());
        if (dto.getLastName() != null) participant.setLastName(dto.getLastName().trim());
        if (dto.getPhoneNumber() != null) participant.setPhoneNumber(trimToNull(dto.getPhoneNumber()));
        if (dto.getRemarks() != null) participant.setRemarks(trimToNull(dto.getRemarks()));
        if (dto.getConsentGiven() != null) participant.setConsentGiven(dto.getConsentGiven());
    }

    /** Copies the identity fields a correction sends. The age bracket is set by the caller, after the date of birth. */
    public void applyIdentityChanges(final Participant participant, final UpdateParticipantDto dto) {
        if (dto.getMiddleName() != null) participant.setMiddleName(trimToNull(dto.getMiddleName()));
        if (dto.getIdNumberType() != null) participant.setIdNumberType(dto.getIdNumberType());
        if (dto.getIdNumber() != null) participant.setIdNumber(trimToNull(dto.getIdNumber()));
        if (dto.getDateOfBirth() != null) participant.setDateOfBirth(dto.getDateOfBirth());
        if (dto.getGender() != null) participant.setGender(dto.getGender());
        if (dto.getWardId() != null) participant.setWardId(dto.getWardId());
        if (dto.getPersonWithDisability() != null) participant.setPersonWithDisability(dto.getPersonWithDisability());
        if (dto.getRefugee() != null) participant.setRefugee(dto.getRefugee());
    }

    /** {@code place} is the participant's ward and county ({@code null} without a ward); {@code pillarCodes} only the visible ones. */
    public ParticipantResponseDto toResponseDto(final Participant participant, final WardPlaceDto place, final List<String> pillarCodes) {
        return ParticipantResponseDto.builder()
                .id(participant.getId())
                .createdAt(participant.getCreatedAt())
                .updatedAt(participant.getUpdatedAt())
                .status(participant.getStatus())
                .statusDescription(participant.getStatusDescription())
                .deleted(participant.isDeleted())
                .syncRef(participant.getSyncRef())
                .creawId(participant.getCreawId())
                .firstName(participant.getFirstName())
                .middleName(participant.getMiddleName())
                .lastName(participant.getLastName())
                .fullName(participant.getFullName())
                .maskedIdNumber(Masking.maskIdNumber(participant.getIdNumber()))
                .idNumberType(participant.getIdNumberType())
                .dateOfBirth(participant.getDateOfBirth())
                .ageBracket(participant.getAgeBracket())
                .gender(participant.getGender())
                .maskedPhoneNumber(Masking.maskPhone(participant.getPhoneNumber()))
                .wardId(participant.getWardId())
                .wardName(place == null ? null : place.wardName())
                .countyId(place == null ? null : place.countyId())
                .countyName(place == null ? null : place.countyName())
                .personWithDisability(participant.isPersonWithDisability())
                .refugee(participant.isRefugee())
                .consentGiven(participant.isConsentGiven())
                .consentCapturedAt(participant.getConsentCapturedAt())
                .remarks(participant.getRemarks())
                .registeredAt(participant.getRegisteredAt())
                .registeredBy(participant.getRegisteredBy())
                .pillarCodes(pillarCodes)
                .enrollmentCount(pillarCodes.size())
                .build();
    }

    /** The fields a search may show; {@code lastActivityAt} is the latest visible enrolment activity, else the registration. */
    public ParticipantSummaryDto toSummaryDto(final Participant participant, final Instant lastActivityAt) {
        return ParticipantSummaryDto.builder()
                .id(participant.getId())
                .creawId(participant.getCreawId())
                .clientId(participant.getSyncRef())
                .firstName(participant.getFirstName())
                .middleName(participant.getMiddleName())
                .lastName(participant.getLastName())
                .gender(participant.getGender())
                .ageBracket(participant.getAgeBracket())
                .wardId(participant.getWardId())
                .registeredAt(participant.getRegisteredAt())
                .lastActivityAt(lastActivityAt)
                .build();
    }

    /** The full field record; {@code enrolments} must already be limited to the pillars the caller may view. */
    public FieldParticipantResponseDto toFieldResponseDto(final Participant participant, final Instant lastActivityAt,
                                                          final List<ParticipantEnrolmentDto> enrolments) {
        return FieldParticipantResponseDto.builder()
                .id(participant.getId())
                .creawId(participant.getCreawId())
                .clientId(participant.getSyncRef())
                .firstName(participant.getFirstName())
                .middleName(participant.getMiddleName())
                .lastName(participant.getLastName())
                .gender(participant.getGender())
                .ageBracket(participant.getAgeBracket())
                .dateOfBirth(participant.getDateOfBirth())
                .idType(participant.getIdNumberType())
                .maskedIdNumber(Masking.maskIdNumber(participant.getIdNumber()))
                .maskedPhone(Masking.maskPhone(participant.getPhoneNumber()))
                .wardId(participant.getWardId())
                .disability(participant.isPersonWithDisability())
                .refugee(participant.isRefugee())
                .registeredAt(participant.getRegisteredAt())
                .lastActivityAt(lastActivityAt)
                .enrolments(enrolments)
                .build();
    }

    public DuplicateMatchDto toDuplicateMatchDto(final ParticipantSummaryDto summary, final DuplicateMatchDto.MatchedOn matchedOn) {
        return new DuplicateMatchDto(summary, matchedOn);
    }
}

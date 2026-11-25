package com.egroup.creawmerl.platform.participants.dto;

import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.time.LocalDate;

/** An organisation as the portal shows it, with its derived place ({@code wardName}, {@code countyId}, {@code countyName}). */
@Getter
@Builder
public class OrganisationResponseDto {

    private final Integer id;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final String status;
    private final String statusDescription;
    private final boolean deleted;
    private final String name;
    private final String legalForm;
    private final String registrationNumber;
    private final Integer wardId;
    private final String wardName;
    private final Integer countyId;
    private final String countyName;
    private final String address;
    private final Integer boardSize;
    private final Integer boardWomenCount;
    private final Integer boardYouthCount;
    private final Boolean hasBankAccount;
    private final String financialMgmtNotes;
    private final String dueDiligenceStatus;
    private final LocalDate dueDiligenceDate;
}

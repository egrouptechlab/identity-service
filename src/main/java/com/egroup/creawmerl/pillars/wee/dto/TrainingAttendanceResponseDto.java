package com.egroup.creawmerl.pillars.wee.dto;

import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;
import java.time.LocalDate;

/** Field and portal representation of one weekly training attendance record. */
@Builder
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
public class TrainingAttendanceResponseDto {

    private final int id;

    private final Instant createdAt;

    private final String clientId;

    private final String weekLabel;

    private final Integer weekNo;

    private final LocalDate recordedOn;

    private final String daysAttended;

    private final String practicalAssessment;

    private final String trainerNotes;
}

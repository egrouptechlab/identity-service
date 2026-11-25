package com.egroup.creawmerl.pillars.vawg.dto;

import java.time.LocalDate;

/**
 * One VAWG service a survivor received, for rating over the channels: its kind, row id, enrolment, date, status
 * and type code. Never notes, outcomes, agreement terms, case numbers or anyone's name.
 */
public record VawgServiceItemDto(VawgServiceKind kind, Integer id, Integer enrollmentId, LocalDate date, String status,
                                 String serviceType) {
}

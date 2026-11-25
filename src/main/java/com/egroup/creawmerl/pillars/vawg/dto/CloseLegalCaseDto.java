package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/** Closing a legal case ({@code POST /pillars/vawg/legal-cases/:id/close}, {@code CASE_CLOSE}): the date, and the outcome notes when sent. */
public record CloseLegalCaseDto(@NotNull(message = UserMessages.REQUIRED) LocalDate closedDate, String outcomeNotes) {
}

package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.pillars.vawg.model.CounsellingSessionType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.time.LocalDate;
import java.util.UUID;

/**
 * A counselling session to log, from the portal ({@code POST /pillars/vawg/counselling-sessions}) or the app's
 * {@code VAWG_COUNSELLING_SESSION} form: the {@code vawg_counselling_sessions} columns a client sets. Without
 * {@code sessionType}, the enrolment's first session is psychological first aid and later ones follow-ups.
 * At most one counsellor. {@code clientId} is the app's.
 */
@Getter
@Builder
@Jacksonized
public class CreateCounsellingSessionDto {

    @NotNull(message = UserMessages.REQUIRED)
    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer enrollmentId;

    @NotNull(message = UserMessages.REQUIRED)
    private final LocalDate sessionDate;

    private final CounsellingSessionType sessionType;

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer counsellorUserId;

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer counsellorProfessionalId;

    @Size(max = 160)
    private final String counsellorName;

    private final String notes;
    private final UUID clientId;
}

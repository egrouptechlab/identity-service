package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.pillars.vawg.model.CounsellingSessionType;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.time.LocalDate;

/**
 * A correction of a counselling session ({@code PATCH /pillars/vawg/counselling-sessions/:id}): {@code null}
 * leaves a field, {@code ""} clears {@code notes}. Sending any counsellor field sets the counsellor to exactly
 * what was sent ({@code counsellorName: ""} alone removes it). The survivor and the number can't change.
 */
@Getter
@Builder
@Jacksonized
public class UpdateCounsellingSessionDto {

    private final LocalDate sessionDate;
    private final CounsellingSessionType sessionType;

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer counsellorUserId;

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer counsellorProfessionalId;

    @Size(max = 160)
    private final String counsellorName;

    private final String notes;

    /** Whether the body names the counsellor at all. */
    public boolean changesCounsellor() {
        return counsellorUserId != null || counsellorProfessionalId != null || counsellorName != null;
    }
}

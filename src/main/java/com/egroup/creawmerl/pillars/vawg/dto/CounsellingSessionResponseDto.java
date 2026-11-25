package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.platform.people.model.PersonKind;
import com.egroup.creawmerl.pillars.vawg.model.CounsellingSessionType;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.time.LocalDate;

/**
 * A counselling session as both channels read it: the row with the survivor's name and the counsellor's
 * ({@code counsellorName} is the staff member's or professional's name, or the one typed in the app;
 * {@code counsellorKind} is {@code null} for a typed name).
 */
@Getter
@Builder
public class CounsellingSessionResponseDto {

    private final Integer id;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final String status;
    private final Integer enrollmentId;
    private final Integer participantId;
    private final String participantName;
    private final Integer sessionNo;
    private final LocalDate sessionDate;
    private final CounsellingSessionType sessionType;
    private final Integer counsellorUserId;
    private final Integer counsellorProfessionalId;
    private final String counsellorName;
    private final PersonKind counsellorKind;
    private final String notes;
    private final String clientId;
}

package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

/** The filters of the mediation sitting list: a VAWG record list's, plus {@code mediationCaseId}; {@code enrollmentId} gives the sittings of that survivor's mediations. */
@Getter
@Setter
public class MediationSessionFiltersDto extends VawgRecordFiltersDto {

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private Integer mediationCaseId;
}

package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

/** The filters of the court sitting list: a VAWG record list's, plus {@code legalCaseId}; {@code enrollmentId} gives that survivor's sittings. */
@Getter
@Setter
public class CourtSessionFiltersDto extends VawgRecordFiltersDto {

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private Integer legalCaseId;
}

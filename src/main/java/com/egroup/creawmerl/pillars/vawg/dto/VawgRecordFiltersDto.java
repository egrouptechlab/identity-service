package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.shared.dto.PagedFiltersDto;
import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

/** The filters of a VAWG record list: paging, and {@code enrollmentId} for one survivor's records. */
@Getter
@Setter
public class VawgRecordFiltersDto extends PagedFiltersDto {

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private Integer enrollmentId;

}

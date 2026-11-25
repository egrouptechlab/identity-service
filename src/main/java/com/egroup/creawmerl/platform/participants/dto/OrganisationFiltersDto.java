package com.egroup.creawmerl.platform.participants.dto;

import com.egroup.creawmerl.shared.dto.FiltersDto;
import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

/** The filters of the organisation list ({@code GET /organisations}): paging, {@code search} on the name, exact {@code status} and the location filter. */
@Getter
@Setter
public class OrganisationFiltersDto extends FiltersDto {

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private Integer countyId;

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private Integer subCountyId;

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private Integer wardId;

}

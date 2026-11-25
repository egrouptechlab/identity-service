package com.egroup.creawmerl.platform.participants.dto;

import com.egroup.creawmerl.shared.dto.FiltersDto;
import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

/**
 * The filters of the participant registry ({@code GET /participants}): paging, {@code search} on the
 * name, CREAW ID, ID number and phone, exact {@code status}, the two flags, the location filter, and
 * {@code facet}, a comma list of {@code status}, {@code personWithDisability} and {@code refugee}.
 */
@Getter
@Setter
public class ParticipantFiltersDto extends FiltersDto {

    private Boolean personWithDisability;
    private Boolean refugee;

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private Integer countyId;

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private Integer subCountyId;

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private Integer wardId;

    private String facet;

}

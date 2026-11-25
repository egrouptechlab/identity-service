package com.egroup.creawmerl.platform.participants.dto;

import com.egroup.creawmerl.shared.dto.PagedFiltersDto;
import lombok.Getter;
import lombok.Setter;

/**
 * The field app's participant search ({@code GET /field/participants}): {@code search} on the name, CREAW
 * ID, ID number and phone, and {@code notEnrolledIn}, a pillar code or id whose enrolled participants are
 * left out (the "waiting to be enrolled" list).
 */
@Getter
@Setter
public class FieldParticipantFiltersDto extends PagedFiltersDto {

    private String notEnrolledIn;

}

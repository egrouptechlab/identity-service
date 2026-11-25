package com.egroup.creawmerl.platform.programmes.dto;

import lombok.Builder;
import lombok.Getter;
import java.time.LocalDate;

@Getter
@Builder
public class GroupMemberResponseDto {
    private final Integer id;
    private final String name;
    private final Integer participantId;
    private final LocalDate joinedOn;
    private final LocalDate leftOn;
}

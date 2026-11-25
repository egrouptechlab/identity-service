package com.egroup.creawmerl.platform.programmes.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

@Getter
@Builder
@Jacksonized
public class GroupAttendanceAnswersDto {
    @NotNull
    @Valid
    private final AttendanceMembersDto members;
}

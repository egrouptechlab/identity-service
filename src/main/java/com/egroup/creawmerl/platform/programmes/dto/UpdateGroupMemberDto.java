package com.egroup.creawmerl.platform.programmes.dto;

import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;
import java.time.LocalDate;

@Getter
@Builder
@Jacksonized
public class UpdateGroupMemberDto {
    @Pattern(regexp = ValidationPatterns.NOT_BLANK)
    @Size(max = 160)
    private final String name;
    private final LocalDate leftOn;
}

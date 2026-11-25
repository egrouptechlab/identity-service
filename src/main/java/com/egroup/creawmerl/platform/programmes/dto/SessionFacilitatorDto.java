package com.egroup.creawmerl.platform.programmes.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

@Getter
@Builder
@Jacksonized
public class SessionFacilitatorDto {
    @NotNull
    @Pattern(regexp = "USER|PROFESSIONAL|OTHER")
    private final String type;

    @Positive
    private final Integer id;

    @Size(max = 160)
    private final String name;

    @AssertTrue(message = "A staff/professional selection needs an id; OTHER needs a nonblank name and no id.")
    @JsonIgnore
    public boolean isSelectionValid() {
        return "OTHER".equals(type) ? id == null && name != null && !name.isBlank()
                : id != null;
    }
}

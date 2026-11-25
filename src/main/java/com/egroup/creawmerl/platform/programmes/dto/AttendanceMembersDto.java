package com.egroup.creawmerl.platform.programmes.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;
import java.util.List;
import java.util.HashSet;
import java.util.Locale;

@Getter
@Builder
@Jacksonized
public class AttendanceMembersDto {
    private final List<@NotNull @Positive Integer> presentMemberIds;
    private final List<@NotBlank @Size(max = 160) String> addedNames;

    @PositiveOrZero
    private final Integer totalMembers;

    @AssertTrue(message = "Record at least one attendee.")
    @JsonIgnore
    public boolean isNonempty() {
        return (presentMemberIds != null && !presentMemberIds.isEmpty()) || (addedNames != null && !addedNames.isEmpty());
    }

    @AssertTrue(message = "An attendee may appear only once on a sheet.")
    @JsonIgnore
    public boolean isUnique() {
        return (presentMemberIds == null || new HashSet<>(presentMemberIds).size() == presentMemberIds.size())
                && (addedNames == null || addedNames.stream().filter(java.util.Objects::nonNull)
                .map(x -> x.trim().toLowerCase(Locale.ROOT)).distinct().count() == addedNames.size());
    }
}

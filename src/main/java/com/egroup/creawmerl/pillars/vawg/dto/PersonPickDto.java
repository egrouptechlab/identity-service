package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.pillars.vawg.model.PersonPickType;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

/** A person field from the app (mobile contract, PersonPick): a listed assignee by id, or a typed name. */
@Getter
@Builder
@Jacksonized
public class PersonPickDto {

    @NotNull
    private final PersonPickType type;

    @Positive
    private final Integer id;

    @Size(max = 160)
    private final String name;

    @AssertTrue(message = "A staff/professional selection needs an id; OTHER needs a nonblank name and no id.")
    @JsonIgnore
    public boolean isSelectionValid() {
        return type == PersonPickType.OTHER ? id == null && name != null && !name.isBlank() : id != null;
    }

    /** The staff member's id, when this is one. */
    public Integer userId() {
        return type == PersonPickType.USER ? id : null;
    }

    /** The partner professional's id, when this is one. */
    public Integer professionalId() {
        return type == PersonPickType.PROFESSIONAL ? id : null;
    }

    /** The typed name, when the person isn't in the list. */
    public String typedName() {
        return type == PersonPickType.OTHER ? name : null;
    }
}

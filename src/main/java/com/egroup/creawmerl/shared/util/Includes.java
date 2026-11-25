package com.egroup.creawmerl.shared.util;

import com.egroup.creawmerl.shared.exception.ValidationException;
import lombok.experimental.UtilityClass;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/** Reads a record's {@code include} parameter: a comma-separated list of the related lists it may add. */
@UtilityClass
public class Includes {

    /** The names asked for; 422 on {@code include} for a name the record doesn't offer. */
    public Set<String> parse(final String include, final Set<String> offered) {
        if (include == null || include.isBlank()) return Set.of();
        Set<String> asked = Arrays.stream(include.split(",")).map(String::trim).filter(name -> !name.isEmpty()).collect(Collectors.toSet());
        if (!offered.containsAll(asked)) {
            throw ValidationException.field("include", "Use " + String.join(", ", offered.stream().sorted().toList()) + ".");
        }
        return asked;
    }
}

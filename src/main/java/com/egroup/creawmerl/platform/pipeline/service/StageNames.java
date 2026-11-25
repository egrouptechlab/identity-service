package com.egroup.creawmerl.platform.pipeline.service;

import com.egroup.creawmerl.shared.exception.ValidationException;

/** The rules for pipeline and stage names (portal contract, Pipelines): 2 to 160 characters once trimmed. */
final class StageNames {

    static final int MIN_LENGTH = 2;
    static final int MAX_LENGTH = 160;

    private StageNames() {
    }

    /** {@code name} trimmed; 422 on {@code field} when it is missing or its length is out of range. */
    static String requireName(final String field, final String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.length() < MIN_LENGTH || trimmed.length() > MAX_LENGTH) {
            throw ValidationException.field(field, "Use %d to %d characters.".formatted(MIN_LENGTH, MAX_LENGTH));
        }
        return trimmed;
    }
}

package com.egroup.creawmerl.platform.participants.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** A participant's gender, stored by name in {@code participant.gender}. A constant that rows use is never removed. */
@Getter
@RequiredArgsConstructor
public enum Gender {

    FEMALE("Female"),
    MALE("Male"),
    INTERSEX("Intersex"),
    PREFER_NOT_TO_SAY("Prefer not to say");

    /** The name shown in {@code /references}. */
    private final String label;
}

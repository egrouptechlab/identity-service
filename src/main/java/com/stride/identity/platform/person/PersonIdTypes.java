package com.stride.identity.platform.person;

import java.util.Set;
import lombok.experimental.UtilityClass;

/** The identity documents a person can be known by, stored in {@code person.id_type}. */
@UtilityClass
public class PersonIdTypes {
    public static final String NATIONAL_ID = "NATIONAL_ID";
    public static final String PASSPORT = "PASSPORT";
    public static final String ALIEN_ID = "ALIEN_ID";
    public static final Set<String> ALL = Set.of(NATIONAL_ID, PASSPORT, ALIEN_ID);
}

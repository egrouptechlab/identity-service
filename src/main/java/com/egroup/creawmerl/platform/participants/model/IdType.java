package com.egroup.creawmerl.platform.participants.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * The kind of identity document a participant's {@code id_number} comes from, stored by name in
 * {@code participant.id_number_type}. {@link #NO_ID} is the only one without a number.
 */
@Getter
@RequiredArgsConstructor
public enum IdType {

    NATIONAL_ID("National ID"),
    PASSPORT("Passport"),
    BIRTH_CERTIFICATE("Birth certificate"),
    REFUGEE_ID("Refugee ID"),
    ALIEN_ID("Alien ID"),
    NO_ID("No ID");

    /** The name shown in {@code /references}. */
    private final String label;
}

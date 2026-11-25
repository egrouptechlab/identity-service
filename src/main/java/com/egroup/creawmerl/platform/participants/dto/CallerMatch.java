package com.egroup.creawmerl.platform.participants.dto;

/** How many eligible participants a caller's phone or ID number points to. */
public enum CallerMatch {
    /** Exactly one eligible participant. */
    ONE,
    /** Several participants share the phone, so the ID number must say which one is calling. */
    SEVERAL,
    /** No eligible participant. */
    NONE
}

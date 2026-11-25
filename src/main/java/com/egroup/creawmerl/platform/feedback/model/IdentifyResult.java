package com.egroup.creawmerl.platform.feedback.model;

/** The answer to identifying a channel caller (channel API, Identify). */
public enum IdentifyResult {
    /** Linked to one participant; a caller token comes with it. */
    IDENTIFIED,
    /** Several participants share the phone: the channel asks for the ID number. */
    SEVERAL,
    /** No eligible participant has the phone: the channel asks for the ID number. */
    NOT_FOUND,
    /** The ID number doesn't match exactly one eligible participant. */
    NOT_CONFIRMED
}

package com.egroup.creawmerl.platform.feedback.model;

/** How the person giving feedback was identified, stored by name in {@code feedback.identified_by}. */
public enum IdentifiedBy {
    /** The phone is on the participant's record. */
    PHONE,
    /** The participant's ID number, from a phone that may not be theirs. */
    ID_NUMBER,
    /** Anonymous: no participant linked. */
    NONE
}

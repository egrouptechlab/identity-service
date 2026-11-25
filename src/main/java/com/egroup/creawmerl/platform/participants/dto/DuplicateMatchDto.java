package com.egroup.creawmerl.platform.participants.dto;

/** A registered participant who may be the person being registered, and which identifier matched. */
public record DuplicateMatchDto(ParticipantSummaryDto participant, MatchedOn matchedOn) {

    /** The identifier that matched: the CREAW ID, the ID number (ignoring case) or the normalised phone. */
    public enum MatchedOn {
        CREAW_ID,
        ID_NUMBER,
        PHONE
    }
}

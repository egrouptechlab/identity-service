package com.egroup.creawmerl.platform.feedback.dto;

import com.egroup.creawmerl.platform.feedback.model.IdentifiedBy;
import com.egroup.creawmerl.platform.feedback.model.IdentifyResult;

/** The identify answer; {@code callerToken} and {@code identifiedBy} only with {@code IDENTIFIED}. {@code toString()} leaves the token out. */
public record IdentifyResultDto(IdentifyResult result, String callerToken, IdentifiedBy identifiedBy) {

    @Override
    public String toString() {
        return "IdentifyResultDto[result=%s, identifiedBy=%s]".formatted(result, identifiedBy);
    }
}

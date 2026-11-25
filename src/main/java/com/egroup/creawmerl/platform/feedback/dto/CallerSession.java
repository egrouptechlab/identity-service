package com.egroup.creawmerl.platform.feedback.dto;

import com.egroup.creawmerl.platform.feedback.model.IdentifiedBy;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.Map;

/**
 * The value stored at {@code channel:caller:<hash(token)>}: the participant a caller token stands for, how they
 * were identified, and the refs their context handed out. Never an ID number or a phone.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CallerSession(Integer participantId, IdentifiedBy identifiedBy, Map<String, ChannelRef> refs) {

    public CallerSession {
        refs = refs == null ? Map.of() : Map.copyOf(refs);
    }
}

package com.egroup.creawmerl.platform.feedback.service;

import com.egroup.creawmerl.platform.feedback.config.FeedbackChannelProperties;
import com.egroup.creawmerl.platform.feedback.dto.IdentifyCallerRequestDto;
import com.egroup.creawmerl.platform.feedback.dto.IdentifyResultDto;
import com.egroup.creawmerl.platform.feedback.model.IdentifiedBy;
import com.egroup.creawmerl.platform.feedback.model.IdentifyResult;
import com.egroup.creawmerl.platform.participants.dto.CallerMatch;
import com.egroup.creawmerl.platform.participants.dto.CallerMatchDto;
import com.egroup.creawmerl.platform.participants.service.participant.CallerIdentificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Identifies a channel caller (channel API, Identify): by the calling phone, or by an ID or CREAW number when the
 * phone isn't enough. Only {@code IDENTIFIED} gets a caller token. The backend answers the trusted channels service
 * plainly; hiding whether someone is registered is the menu's job, which shows the same screen for every failure.
 * No second check and no try limit (D2, 2026-11-07). The ID number is checked and dropped: it never reaches a log,
 * Redis, a row or an audit entry, and identifying a caller writes no row.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChannelIdentificationService {

    private final CallerIdentificationService callerIdentification;
    private final CallerTokenService callerTokens;
    private final FeedbackChannelProperties properties;

    public IdentifyResultDto identify(final IdentifyCallerRequestDto request) {
        IdentifyResultDto result = request.idNumber() == null ? byPhone(request.phone()) : byIdNumber(request);
        log.info("[CHANNEL][Identify] caller identify answered: result={}, identifiedBy={}", result.result(), result.identifiedBy());
        return result;
    }

    private IdentifyResultDto byPhone(final String phone) {
        CallerMatchDto match = callerIdentification.byPhone(phone, properties.minimumAge());
        return switch (match.match()) {
            case ONE -> identified(match.participantId(), IdentifiedBy.PHONE);
            case SEVERAL -> new IdentifyResultDto(IdentifyResult.SEVERAL, null, null);
            case NONE -> new IdentifyResultDto(IdentifyResult.NOT_FOUND, null, null);
        };
    }

    private IdentifyResultDto byIdNumber(final IdentifyCallerRequestDto request) {
        CallerMatchDto match = callerIdentification.byIdNumber(request.idNumber(), request.phone(), properties.minimumAge());
        if (match.match() != CallerMatch.ONE) return new IdentifyResultDto(IdentifyResult.NOT_CONFIRMED, null, null);
        return identified(match.participantId(), match.ownPhone() ? IdentifiedBy.PHONE : IdentifiedBy.ID_NUMBER);
    }

    private IdentifyResultDto identified(final int participantId, final IdentifiedBy identifiedBy) {
        return new IdentifyResultDto(IdentifyResult.IDENTIFIED, callerTokens.issue(participantId, identifiedBy), identifiedBy);
    }
}

package com.egroup.creawmerl.platform.feedback.service;

import com.egroup.creawmerl.platform.feedback.config.FeedbackChannelProperties;
import com.egroup.creawmerl.platform.feedback.config.FeedbackProperties;
import com.egroup.creawmerl.platform.feedback.dto.ChannelReferenceDataDto;
import com.egroup.creawmerl.platform.feedback.mapper.FeedbackChannelMapper;
import com.egroup.creawmerl.platform.feedback.model.FeedbackChannel;
import com.egroup.creawmerl.platform.location.dto.CountyNodeResponseDto;
import com.egroup.creawmerl.platform.location.service.LocationService;
import com.egroup.creawmerl.platform.people.service.PartnerInstitutionService;
import com.egroup.creawmerl.shared.util.Hashing;
import com.egroup.creawmerl.shared.util.JsonUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Reference data for the channels service (channel API, Reference data): the same for every caller, so the
 * channels service caches it and refreshes cheaply with the {@code ETag}. Active counties, the facilities callers
 * can rate (active partner institutions, excluded types left out), the answer codes {@code FeedbackService}
 * accepts, and the neutral label texts in each language.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChannelReferenceDataService {

    private static final int ETAG_LENGTH = 16;

    private final LocationService locationService;
    private final PartnerInstitutionService partnerInstitutionService;
    private final FeedbackProperties feedbackProperties;
    private final FeedbackChannelProperties channelProperties;
    private final FeedbackChannelMapper mapper;

    public ChannelReferenceDataDto referenceData() {
        return new ChannelReferenceDataDto(
                locationService.listLocationTree().stream().filter(CountyNodeResponseDto::active)
                        .map(mapper::toCounty).toList(),
                partnerInstitutionService.listActiveFacilities(channelProperties.excludedInstitutionTypes()),
                feedbackProperties.problemCategories(),
                feedbackProperties.contactReasons(),
                feedbackProperties.callbackTimes(),
                feedbackProperties.answers(),
                commentMaxByChannel(),
                feedbackProperties.languages(),
                channelProperties.labels());
    }

    /** A short hash of the payload: equal payloads, equal tags. */
    public String etagOf(final ChannelReferenceDataDto data) {
        return Hashing.hashSha256(JsonUtils.toJson(data)).substring(0, ETAG_LENGTH);
    }

    /** The comment caps keyed by the channel names the API uses ({@code USSD}), not the lower-case setting keys. */
    private Map<String, Integer> commentMaxByChannel() {
        return Arrays.stream(FeedbackChannel.values())
                .filter(channel -> feedbackProperties.commentMax().containsKey(channel.name().toLowerCase(Locale.ROOT)))
                .collect(Collectors.toMap(Enum::name, channel -> Objects.requireNonNull(
                        feedbackProperties.commentMax().get(channel.name().toLowerCase(Locale.ROOT)))));
    }
}

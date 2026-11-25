package com.egroup.creawmerl.platform.feedback.dto;

import com.egroup.creawmerl.platform.feedback.config.FeedbackChannelProperties.LabelText;
import com.egroup.creawmerl.platform.people.dto.FacilityOptionDto;

import java.util.List;
import java.util.Map;

/** What every caller's menu needs (channel API, Reference data): the same for everyone, cached by the channels service. */
public record ChannelReferenceDataDto(List<ChannelCountyDto> counties, List<FacilityOptionDto> facilities, List<String> problemCategories,
                                      List<String> contactReasons, List<String> callbackTimes, Map<String, List<String>> answers,
                                      Map<String, Integer> commentMax, List<String> languages, Map<String, LabelText> labels) {
}

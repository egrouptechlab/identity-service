package com.egroup.creawmerl.platform.feedback.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;
import java.util.Map;

/**
 * Feedback tunables ({@code merl.feedback.*}, listed in application.yml): the codes a submission may use
 * and the comment length per channel. Changing a list changes what channels may send, with no code change.
 *
 * @param problemCategories {@code categoryCode} values for a problem report
 * @param contactReasons    {@code categoryCode} values for a call-back request
 * @param callbackTimes     {@code callbackTime} values
 * @param languages         {@code language} values
 * @param answers           allowed answer codes per question code
 * @param commentMax        the longest comment per channel, keyed by the channel name in lower case
 */
@ConfigurationProperties("merl.feedback")
public record FeedbackProperties(
        List<String> problemCategories,
        List<String> contactReasons,
        List<String> callbackTimes,
        @DefaultValue({"en", "sw"}) List<String> languages,
        Map<String, List<String>> answers,
        Map<String, Integer> commentMax) {

    public FeedbackProperties {
        problemCategories = problemCategories == null ? List.of() : List.copyOf(problemCategories);
        contactReasons = contactReasons == null ? List.of() : List.copyOf(contactReasons);
        callbackTimes = callbackTimes == null ? List.of() : List.copyOf(callbackTimes);
        languages = languages == null ? List.of() : List.copyOf(languages);
        answers = answers == null ? Map.of() : Map.copyOf(answers);
        commentMax = commentMax == null ? Map.of() : Map.copyOf(commentMax);
    }
}

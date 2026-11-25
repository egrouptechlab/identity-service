package com.egroup.creawmerl.platform.feedback.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Channel API tunables ({@code merl.feedback.channel.*}, listed in application.yml).
 *
 * @param minimumAge               callers younger than this, or whose age isn't known, are never identified (18)
 * @param contextDays              how far back the caller's sessions and services are listed (60)
 * @param contextMaxItems          the most items in each context list (20)
 * @param callerTokenTtl           how long a caller token lasts, long enough for the retry queue (24 h)
 * @param excludedInstitutionTypes partner institution types callers can't rate
 * @param labels                   the neutral menu text per label code, in English and Kiswahili
 */
@ConfigurationProperties("merl.feedback.channel")
public record FeedbackChannelProperties(
        @DefaultValue("18") int minimumAge,
        @DefaultValue("60") int contextDays,
        @DefaultValue("20") int contextMaxItems,
        @DefaultValue("24h") Duration callerTokenTtl,
        List<String> excludedInstitutionTypes,
        Map<String, LabelText> labels) {

    /** The labels every item falls back to, so each must have text in both languages before the service starts. */
    public static final List<String> FALLBACK_LABELS = List.of("VAWG_PROGRAMME", "VAWG_SUPPORT",
            "WEE_PROGRAMME", "WEE_GROUP", "WEE_SESSION", "WEE_TRAINING",
            "SRHR_PROGRAMME", "SRHR_GROUP", "SRHR_SESSION",
            "LEADERSHIP_PROGRAMME", "LEADERSHIP_GROUP", "LEADERSHIP_SESSION");

    /** @throws IllegalStateException when a fallback label is missing or lacks English or Kiswahili text, so startup fails */
    public FeedbackChannelProperties {
        excludedInstitutionTypes = excludedInstitutionTypes == null ? List.of() : List.copyOf(excludedInstitutionTypes);
        labels = labels == null ? Map.of() : Map.copyOf(labels);
        requireFallbacks(labels);
    }

    private static void requireFallbacks(final Map<String, LabelText> labels) {
        List<String> incomplete = FALLBACK_LABELS.stream()
                .filter(code -> !labels.containsKey(code) || isBlank(labels.get(code).en()) || isBlank(labels.get(code).sw()))
                .toList();
        if (!incomplete.isEmpty()) {
            throw new IllegalStateException("merl.feedback.channel.labels needs en and sw text for: " + String.join(", ", incomplete));
        }
    }

    private static boolean isBlank(final String text) {
        return text == null || text.isBlank();
    }

    /** One label's text in each language. */
    public record LabelText(String en, String sw) {
    }
}

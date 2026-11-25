package com.egroup.creawmerl.platform.feedback.config;

import com.egroup.creawmerl.platform.feedback.config.FeedbackChannelProperties.LabelText;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("FeedbackChannelProperties: the neutral labels the channels show")
class FeedbackChannelPropertiesTest {

    private static Map<String, LabelText> everyFallback() {
        Map<String, LabelText> labels = new HashMap<>();
        for (String pillar : List.of("WEE", "SRHR", "LEADERSHIP")) {
            for (String use : List.of("PROGRAMME", "GROUP", "SESSION")) labels.put(pillar + "_" + use, new LabelText("x", "y"));
        }
        labels.put("VAWG_PROGRAMME", new LabelText("Support", "Msaada"));
        labels.put("VAWG_SUPPORT", new LabelText("Support session", "Kikao cha msaada"));
        labels.put("WEE_TRAINING", new LabelText("Skills training", "Mafunzo ya ujuzi"));
        return labels;
    }

    private static FeedbackChannelProperties with(final Map<String, LabelText> labels) {
        return new FeedbackChannelProperties(18, 60, 20, Duration.ofHours(24), List.of(), labels);
    }

    @Test
    @DisplayName("the service starts when every fallback label has English and Kiswahili text")
    void complete() {
        assertThatCode(() -> with(everyFallback())).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("the service won't start when a fallback label is missing, or has no Kiswahili text")
    void incomplete() {
        Map<String, LabelText> missing = everyFallback();
        missing.remove("VAWG_SUPPORT");
        Map<String, LabelText> noKiswahili = everyFallback();
        noKiswahili.put("SRHR_SESSION", new LabelText("Health club", " "));

        assertThatThrownBy(() -> with(missing)).isInstanceOf(IllegalStateException.class).hasMessageContaining("VAWG_SUPPORT");
        assertThatThrownBy(() -> with(noKiswahili)).isInstanceOf(IllegalStateException.class).hasMessageContaining("SRHR_SESSION");
    }
}

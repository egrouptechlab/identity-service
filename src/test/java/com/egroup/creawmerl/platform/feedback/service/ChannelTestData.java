package com.egroup.creawmerl.platform.feedback.service;

import com.egroup.creawmerl.platform.feedback.config.FeedbackChannelProperties;
import com.egroup.creawmerl.platform.feedback.config.FeedbackChannelProperties.LabelText;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/** Shared values for the channel API tests: the channel settings with every fallback label. */
final class ChannelTestData {

    static final Map<String, LabelText> LABELS = Map.ofEntries(
            Map.entry("VAWG_PROGRAMME", new LabelText("Support", "Msaada")),
            Map.entry("VAWG_SUPPORT", new LabelText("Support session", "Kikao cha msaada")),
            Map.entry("WEE_PROGRAMME", new LabelText("Business support", "Msaada wa biashara")),
            Map.entry("WEE_GROUP", new LabelText("Business group", "Kikundi cha biashara")),
            Map.entry("WEE_SESSION", new LabelText("Business training", "Mafunzo ya biashara")),
            Map.entry("WEE_TRAINING", new LabelText("Skills training", "Mafunzo ya ujuzi")),
            Map.entry("SRHR_PROGRAMME", new LabelText("Health talks", "Mazungumzo ya afya")),
            Map.entry("SRHR_GROUP", new LabelText("Health club", "Klabu ya afya")),
            Map.entry("SRHR_SESSION", new LabelText("Health club", "Klabu ya afya")),
            Map.entry("GROUP_MENTORSHIP", new LabelText("Mentorship group", "Kikundi cha ushauri")),
            Map.entry("LEADERSHIP_PROGRAMME", new LabelText("Leadership", "Uongozi")),
            Map.entry("LEADERSHIP_GROUP", new LabelText("Leadership group", "Kikundi cha uongozi")),
            Map.entry("LEADERSHIP_SESSION", new LabelText("Leadership session", "Kikao cha uongozi")));

    static final FeedbackChannelProperties PROPERTIES = new FeedbackChannelProperties(18, 60, 20, Duration.ofHours(24),
            List.of("COURT"), LABELS);

    private ChannelTestData() {
    }
}

package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.shared.config.ConfigListItem;
import com.egroup.creawmerl.shared.config.ReferenceProperties;
import com.egroup.creawmerl.shared.exception.ValidationException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import java.util.List;
import java.util.Objects;

/** Uses the same configured options published in references, without depending on its aggregator. */
@Component
@RequiredArgsConstructor
public class ProgrammeOptions {
    private final ReferenceProperties properties;

    public void requireOption(final String list, final String code, final String parent, final String field) {
        boolean valid = properties.lists().getOrDefault(list, List.of()).stream()
                .anyMatch(item -> item.active() && item.code().equals(code) && Objects.equals(item.parentCode(), parent));
        if (!valid) throw ValidationException.field(field, "Choose an active option from " + list + ".");
    }

    /** The list a group's {@code type_code} comes from: SRHR group types, otherwise WEE training tracks. */
    public static String groupTypeList(final String pillarCode) {
        return "SRHR".equals(pillarCode) ? "SRHR_GROUP_TYPE" : "WEE_TRAINING_TRACK";
    }

    /** The label of {@code code} in {@code list}, retired options included so old rows still read; {@code null} when unlisted. */
    public String findLabel(final String list, final String code) {
        if (code == null) return null;
        return properties.lists().getOrDefault(list, List.of()).stream()
                .filter(item -> item.code().equals(code))
                .map(ConfigListItem::label)
                .findFirst().orElse(null);
    }
}

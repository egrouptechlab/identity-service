package com.egroup.creawmerl.shared.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;
import java.util.Map;

/**
 * Reference data kept in configuration ({@code merl.reference.*}, listed in application.yml).
 *
 * @param lists the fixed option lists by list code ({@code PROFESSION_SERVICE}), in the order written: the
 *              lists that have no reference table (mobile contract, Reference data)
 */
@ConfigurationProperties("merl.reference")
public record ReferenceProperties(Map<String, List<ConfigListItem>> lists) {

    /** Treats a missing {@code lists} as empty. */
    public ReferenceProperties {
        lists = lists == null ? Map.of() : lists;
    }
}

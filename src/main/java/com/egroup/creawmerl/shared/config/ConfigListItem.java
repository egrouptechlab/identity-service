package com.egroup.creawmerl.shared.config;

import org.springframework.boot.context.properties.bind.DefaultValue;

/** One option of a config list; {@code parentCode} points to an option of another list. */
public record ConfigListItem(String code, String label, int order, @DefaultValue("true") boolean active, String parentCode) {
}

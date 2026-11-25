package com.egroup.creawmerl.platform.programmes.repository;

import java.time.LocalDate;

/** Sessions of an activity type held without a curriculum topic, by content summary. */
public record OtherTopicDeliveryRow(int activityTypeId, String name, long sessions, LocalDate lastDelivered) {
}

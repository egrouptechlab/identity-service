package com.egroup.creawmerl.platform.programmes.repository;

import java.time.LocalDate;

/** Sessions held on one curriculum topic. */
public record TopicDeliveryRow(int topicId, long sessions, LocalDate lastDelivered) {
}

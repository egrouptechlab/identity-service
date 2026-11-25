package com.egroup.creawmerl.platform.programmes.repository;

import java.time.LocalDate;

/** WEE group training sessions held on one module topic. */
public record TrainingDeliveryRow(String moduleCode, String topicCode, long sessions, LocalDate lastDelivered) {
}

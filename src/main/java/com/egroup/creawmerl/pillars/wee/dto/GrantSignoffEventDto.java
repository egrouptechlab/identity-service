package com.egroup.creawmerl.pillars.wee.dto;

import java.time.Instant;

/** One step in an application's history: {@code CREATED}, {@code PREPARED}, … {@code SENT_BACK}. */
public record GrantSignoffEventDto(String event, String byName, Instant at) {
}

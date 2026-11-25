package com.egroup.creawmerl.platform.enrolment.dto;

import java.time.Instant;

/** One progress figure of an enrolment ({@code PROGRESS_METRIC} code), from the pillar's own module; {@code target} is {@code null} when open-ended. */
public record ProgressDto(String code, long count, Integer target, Instant lastAt) {
}

package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.mapper.TrainingEnrollmentMapper;
import com.egroup.creawmerl.pillars.wee.model.TrainingEnrollment;
import com.egroup.creawmerl.shared.exception.ValidationException;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/** Resulting placement lifecycle rules and training value conversions. */
final class TrainingRules {

    private static final Pattern WEEK_LABEL = Pattern.compile("(?i)^week\\s+([1-9][0-9]*)$");

    private TrainingRules() {
    }

    static void validateLifecycle(final TrainingEnrollment placement) {
        String trainingStatus = TrainingEnrollmentMapper.normalizeTrainingStatus(placement.getTrainingStatus());
        if ("ongoing".equals(trainingStatus)) {
            if (placement.getCompletionDate() != null) {
                throw ValidationException.field("completionDate", "An ongoing placement can't have a completion date.");
            }
            if (placement.getCurrentWorkStatus() != null) {
                throw ValidationException.field("currentWorkStatus", "An ongoing placement can't have a work status.");
            }
            if (placement.getWorkstation() != null) {
                throw ValidationException.field("workstation", "An ongoing placement can't have a workstation.");
            }
            return;
        }
        if (placement.getStartDate() == null) {
            throw ValidationException.field("startDate", "A start date is required for a completed or dropped-out placement.");
        }
        if (placement.getCompletionDate() == null || placement.getCompletionDate().isBefore(placement.getStartDate())) {
            throw ValidationException.field("completionDate", "Completion date must be on or after the start date.");
        }
    }

    static int requireWeekNumber(final String week) {
        Matcher matcher = WEEK_LABEL.matcher(week == null ? "" : week.trim());
        if (!matcher.matches()) throw ValidationException.field("week", "Use a week label such as Week 7.");
        try {
            return Integer.parseInt(matcher.group(1));
        } catch (NumberFormatException exception) {
            throw ValidationException.field("week", "The week number is too large.");
        }
    }

    static String normalizeWorkStatus(final String value) {
        String normalized = trimToNull(value);
        return normalized == null ? null : normalized.toLowerCase(Locale.ROOT);
    }
}

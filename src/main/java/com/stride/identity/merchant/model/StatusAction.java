package com.stride.identity.merchant.model;

import com.stride.identity.shared.exception.ValidationException;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/** The {@code action} sent to a {@code .../status} route; each service maps it to its own entity's status. */
public enum StatusAction {
    SUSPEND,
    REACTIVATE,
    REVOKE;

    /** Every action except {@code REACTIVATE} must say why. */
    public boolean needsReason() {
        return this != REACTIVATE;
    }

    /**
     * @param allowed the actions this route accepts
     * @throws ValidationException when {@code value} is not one of {@code allowed}
     */
    public static StatusAction parse(String value, StatusAction... allowed) {
        return Arrays.stream(allowed)
                .filter(action -> action.name().equals(value))
                .findFirst()
                .orElseThrow(() -> ValidationException.field("action", "Use " + describe(List.of(allowed)) + "."));
    }

    private static String describe(List<StatusAction> actions) {
        List<String> names = actions.stream().map(Enum::name).toList();
        return names.size() == 1 ? names.getFirst() : names.subList(0, names.size() - 1).stream().collect(Collectors.joining(", ")) + " or " + names.getLast();
    }
}

package com.stride.identity.merchant.model;

import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.platform.reference.StatusCodes;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/** The {@code action} sent to a {@code .../status} route, and the status it leads to. */
public enum StatusAction {
    SUSPEND(StatusCodes.SUSPENDED),
    REACTIVATE(StatusCodes.ACTIVE),
    REVOKE(StatusCodes.REVOKED);

    private final String resultingStatus;

    StatusAction(final String resultingStatus) {
        this.resultingStatus = resultingStatus;
    }

    public String resultingStatus() {
        return resultingStatus;
    }

    /** Every action except {@code REACTIVATE} must say why. */
    public boolean needsReason() {
        return this != REACTIVATE;
    }

    /**
     * @param allowed the actions this route accepts
     * @throws ValidationException when {@code value} is not one of {@code allowed}
     */
    public static StatusAction parse(final String value, final StatusAction... allowed) {
        return Arrays.stream(allowed)
                .filter(action -> action.name().equals(value))
                .findFirst()
                .orElseThrow(() -> ValidationException.field("action", "Use " + describe(List.of(allowed)) + "."));
    }

    private static String describe(final List<StatusAction> actions) {
        List<String> names = actions.stream().map(Enum::name).toList();
        return names.size() == 1 ? names.getFirst()
                : names.subList(0, names.size() - 1).stream().collect(Collectors.joining(", ")) + " or " + names.getLast();
    }
}

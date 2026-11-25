package com.stride.onboarding.shared.util;

import java.util.List;

/** Helpers for id lists passed to {@code ... in :ids} queries. */
public final class IdLists {

    /** An id no row has; SQL Server rejects an empty {@code IN ()} list. */
    private static final long NO_SUCH_ID = -1L;

    private IdLists() {
    }

    /** {@code ids} itself, or a list matching no row when it is empty. */
    public static List<Long> orNoMatch(final List<Long> ids) {
        return ids.isEmpty() ? List.of(NO_SUCH_ID) : ids;
    }
}

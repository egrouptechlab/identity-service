package com.stride.identity.shared.util;

import java.util.List;
import lombok.experimental.UtilityClass;

/** Helpers for id lists passed to {@code ... in :ids} queries. */
@UtilityClass
public class IdLists {

    /** An id no row has; SQL Server rejects an empty {@code IN ()} list. */
    private static final long NO_SUCH_ID = -1L;

    /** {@code ids} itself, or a list matching no row when it is empty. */
    public static List<Long> orNoMatch(final List<Long> ids) {
        return ids.isEmpty() ? List.of(NO_SUCH_ID) : ids;
    }
}

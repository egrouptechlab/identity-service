package com.stride.identity.shared.util;

import com.stride.identity.shared.exception.ConflictException;
import java.time.Clock;
import java.time.Instant;
import lombok.experimental.UtilityClass;

/**
 * Optimistic checks for rows the portal edits by echoing the {@code updatedAt} it loaded. The
 * portal contract sends that value, so it is compared here. There is no JPA {@code @Version}: two
 * edits arriving within the same moment can still both pass this check, and the later write wins.
 */
@UtilityClass
public class RowVersions {

    /**
     * @throws ConflictException 409 when the caller's {@code loaded} value is missing or no longer current
     */
    public static void requireCurrent(Instant current, Instant loaded, String message) {
        if (loaded == null || !loaded.equals(current)) {
            throw new ConflictException(message);
        }
    }

    /**
     * The next {@code updated_at}: now at database precision, or one second past {@code current}
     * when now isn't later (two edits inside one stored tick), so every edit changes the value a
     * caller must echo.
     */
    public static Instant nextUpdatedAt(Instant current, Clock clock) {
        Instant now = DbTime.now(clock);
        return current != null && !now.isAfter(current) ? current.plusSeconds(1) : now;
    }
}

package com.egroup.creawmerl.shared.lookup;

import com.egroup.creawmerl.shared.dto.ReferenceListItemResponseDto;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.model.BaseEntity;
import com.egroup.creawmerl.shared.model.RecordStatus;
import org.springframework.data.domain.Page;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/** The rules every lookup shares, whichever module owns it (portal contract, Lookups). */
public final class LookupRules {

    public static final String NAME_TAKEN = "Lookup name already exists.";

    /** Generated codes stay short enough for a {@code _n} suffix within the 60-character column. */
    private static final int CODE_STEM_LENGTH = 56;

    private LookupRules() {
    }

    /** 422 {@code DUPLICATE} when {@code clash} is a row other than {@code selfId} (retired rows count). */
    public static void requireUniqueName(final Optional<? extends BaseEntity> clash, final Integer selfId) {
        if (clash.isPresent() && !clash.get().getId().equals(selfId)) {
            throw ValidationException.duplicate("name", NAME_TAKEN);
        }
    }

    /** 422 when a PATCH sends a parent id other than the one the row was created under. */
    public static void requireSameParent(final String field, final Integer current, final Integer sent) {
        if (sent != null && !sent.equals(current)) {
            throw ValidationException.field(field, "This can't change after the item is created.");
        }
    }

    /** Applies a change's {@code status} and {@code status_description}, and {@code is_deleted} when deleting or restoring. */
    public static void applyStatus(final BaseEntity row, final RecordStatus status, final String statusDescription, final Boolean deleted) {
        if (status != null) row.setStatus(status.name());
        if (statusDescription != null) row.setStatusDescription(trimToNull(statusDescription));
        if (deleted != null) row.setDeleted(deleted);
    }

    /** How a change through a {@code change…(id, dto, deleted)} method is logged: {@code updated}, {@code deleted} or {@code restored}. */
    public static String describeChange(final Boolean deleted) {
        if (deleted == null) return "updated";
        return deleted ? "deleted" : "restored";
    }

    /** Whether the row is turning active: a reactivation or a restore. */
    public static boolean isReactivated(final boolean wasActive, final BaseEntity row) {
        return !wasActive && row.isActive();
    }

    /** Whether the row is turning inactive: a deactivation or a delete. */
    public static boolean isDeactivated(final boolean wasActive, final BaseEntity row) {
        return wasActive && !row.isActive();
    }

    /** Maps rows already in display order to {@code /references} options, numbering them from 1 as their {@code order}. */
    public static <T> List<ReferenceListItemResponseDto> numbered(final List<T> rows, final BiFunction<T, Integer, ReferenceListItemResponseDto> mapper) {
        return IntStream.range(0, rows.size()).mapToObj(i -> mapper.apply(rows.get(i), i + 1)).toList();
    }

    /** The distinct, non-null ids the page's rows point to, e.g. their parents, to read in one query. */
    public static <T> List<Integer> linkedIds(final Page<T> page, final Function<T, Integer> link) {
        return page.getContent().stream().map(link).filter(Objects::nonNull).distinct().toList();
    }

    /**
     * The stable code for a new row: its name in UPPER_SNAKE ({@code IPV — physical} →
     * {@code IPV_PHYSICAL}), with {@code _2}, {@code _3}… added until {@code taken} says it is free.
     * Codes never change after create, so renaming a row keeps the code clients store.
     */
    public static String generateCode(final String name, final Predicate<String> taken) {
        String stem = Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("[^A-Za-z0-9]+", "_")
                .replaceAll("^_+|_+$", "")
                .toUpperCase(Locale.ROOT);
        stem = stem.isEmpty() ? "ITEM" : stem.substring(0, Math.min(stem.length(), CODE_STEM_LENGTH));
        String code = stem;
        for (int suffix = 2; taken.test(code); suffix++) {
            code = stem + "_" + suffix;
        }
        return code;
    }
}

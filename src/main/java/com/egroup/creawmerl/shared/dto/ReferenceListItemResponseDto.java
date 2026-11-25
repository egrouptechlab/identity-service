package com.egroup.creawmerl.shared.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;

/**
 * An option in a {@code /references} list. Items from a table carry the row {@code id}, and
 * {@code code} when the table has one; items from an enum carry only its {@code code}. A child points
 * to its parent with {@code parentCode}, or {@code parentId} when the parent's code isn't unique. The
 * last four are set only on the lists that have them ({@code CASE_TYPE}, {@code PARTNER_INSTITUTION});
 * null fields are left out of the JSON.
 */
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
public class ReferenceListItemResponseDto {

    private final Integer id;

    private final String code;

    private final String label;

    private final int order;

    private final boolean active;

    private final String parentCode;

    private final Integer parentId;

    private final Boolean requiresP3Prc;

    private final String defaultRoute;

    private final String institutionType;

    private final Integer countyId;
}

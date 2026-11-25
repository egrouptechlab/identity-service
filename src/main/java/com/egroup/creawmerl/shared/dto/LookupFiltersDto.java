package com.egroup.creawmerl.shared.dto;

import java.beans.ConstructorProperties;
import lombok.Getter;
import lombok.Setter;
import org.springframework.web.bind.annotation.BindParam;

/**
 * The filters every lookup list shares ({@code GET /counties}, {@code /wards}, {@code /donors}…):
 * paging, {@code search} on the name, exact
 * {@code status}, the parent id the table has ({@code county_id}, {@code sub_county_id},
 * {@code pillar_id}, {@code activity_type_id}) and {@code includeDeleted=true} for lookup managers.
 * A parent id a resource doesn't have is ignored, like any unknown key.
 */
@Getter
@Setter
public class LookupFiltersDto extends FiltersDto {
    private Integer countyId;
    private Integer subCountyId;
    private Integer pillarId;
    private Integer activityTypeId;

    @ConstructorProperties({"page", "pageSize", "search", "status", "includeDeleted", "countyId", "subCountyId", "pillarId", "activityTypeId"})
    public LookupFiltersDto(final Integer page, final Integer pageSize, final String search, final String status,
                            final Boolean includeDeleted, @BindParam("county_id") final Integer countyId,
                            @BindParam("sub_county_id") final Integer subCountyId, @BindParam("pillar_id") final Integer pillarId,
                            @BindParam("activity_type_id") final Integer activityTypeId) {
        super(page, pageSize, search, status);
        setIncludeDeleted(Boolean.TRUE.equals(includeDeleted));
        this.countyId = countyId;
        this.subCountyId = subCountyId;
        this.pillarId = pillarId;
        this.activityTypeId = activityTypeId;
    }
}

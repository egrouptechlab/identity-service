package com.egroup.creawmerl.platform.usermanagement.dto;

import com.egroup.creawmerl.shared.dto.FiltersDto;
import java.beans.ConstructorProperties;
import lombok.Getter;
import lombok.Setter;

/**
 * The filters of the role-assignment list ({@code GET /admin/role-assignments}): paging, optional
 * exact filters, and {@code includeDeleted=true} for retired assignments.
 */
@Getter
@Setter
public class UserRoleFiltersDto extends FiltersDto {
    private Integer userId;
    private Integer roleId;
    private Integer pillarId;

    @ConstructorProperties({"page", "pageSize", "userId", "roleId", "pillarId", "status", "includeDeleted"})
    public UserRoleFiltersDto(final Integer page, final Integer pageSize, final Integer userId, final Integer roleId,
                              final Integer pillarId, final String status, final Boolean includeDeleted) {
        super(page, pageSize, null, status);
        setIncludeDeleted(Boolean.TRUE.equals(includeDeleted));
        this.userId = userId;
        this.roleId = roleId;
        this.pillarId = pillarId;
    }
}

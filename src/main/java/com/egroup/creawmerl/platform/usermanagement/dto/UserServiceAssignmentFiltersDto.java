package com.egroup.creawmerl.platform.usermanagement.dto;

import com.egroup.creawmerl.platform.usermanagement.model.StaffServiceCode;
import com.egroup.creawmerl.shared.dto.FiltersDto;
import jakarta.validation.constraints.Positive;
import java.beans.ConstructorProperties;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UserServiceAssignmentFiltersDto extends FiltersDto {
    @Positive private Integer userId;
    @Positive private Integer pillarId;
    private StaffServiceCode serviceCode;

    @ConstructorProperties({"page", "pageSize", "userId", "pillarId", "serviceCode", "status"})
    public UserServiceAssignmentFiltersDto(final Integer page, final Integer pageSize, final Integer userId,
                                           final Integer pillarId, final StaffServiceCode serviceCode, final String status) {
        super(page, pageSize, null, status);
        this.userId = userId;
        this.pillarId = pillarId;
        this.serviceCode = serviceCode;
    }
}

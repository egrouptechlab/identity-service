package com.egroup.creawmerl.platform.people.dto;

import com.egroup.creawmerl.platform.people.model.ProfessionType;
import com.egroup.creawmerl.shared.dto.FiltersDto;
import java.beans.ConstructorProperties;
import lombok.Getter;
import lombok.Setter;
import org.springframework.web.bind.annotation.BindParam;

/** The filters of the partner-professional list ({@code GET /admin/professionals}): paging, {@code search} on the names, exact {@code status} and {@code profession_type}. */
@Getter
@Setter
public class PartnerProfessionalFiltersDto extends FiltersDto {
    private ProfessionType professionType;

    @ConstructorProperties({"page", "pageSize", "search", "status", "professionType"})
    public PartnerProfessionalFiltersDto(final Integer page, final Integer pageSize, final String search, final String status,
                                         @BindParam("profession_type") final ProfessionType professionType) {
        super(page, pageSize, search, status);
        this.professionType = professionType;
    }
}

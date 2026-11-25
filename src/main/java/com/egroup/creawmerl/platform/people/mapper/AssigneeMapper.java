package com.egroup.creawmerl.platform.people.mapper;

import com.egroup.creawmerl.platform.people.dto.AssigneeResponseDto;
import com.egroup.creawmerl.platform.people.model.PartnerProfessional;
import com.egroup.creawmerl.platform.people.model.PersonKind;
import com.egroup.creawmerl.platform.usermanagement.dto.StaffMemberDto;
import org.springframework.stereotype.Component;

import java.util.Locale;

/** Builds assignee entries from staff and partner professionals: a name and a short detail (title, or type and institution), never contacts. */
@Component
public class AssigneeMapper {

    static final String STAFF_DETAIL = "CREAW staff";

    /** {@code detail} is the staff member's title, or "CREAW staff". */
    public AssigneeResponseDto toDto(final StaffMemberDto staff) {
        String detail = staff.title() == null || staff.title().isBlank() ? STAFF_DETAIL : staff.title();
        return new AssigneeResponseDto(PersonKind.STAFF, staff.id(), staff.name(), detail);
    }

    /** {@code detail} is the professional's type in words, plus {@code · <institution>} when there is one. */
    public AssigneeResponseDto toDto(final PartnerProfessional professional, final String institutionName) {
        String type = professional.getProfessionType().name().charAt(0) + professional.getProfessionType().name().substring(1).toLowerCase(Locale.ROOT);
        String detail = institutionName == null ? type : type + " · " + institutionName;
        return new AssigneeResponseDto(PersonKind.PROFESSIONAL, professional.getId(), professional.getFullName(), detail);
    }
}

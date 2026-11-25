package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.platform.people.model.AssigneeRole;
import com.egroup.creawmerl.platform.people.model.PersonKind;
import com.egroup.creawmerl.platform.people.service.assignee.AssigneeService;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * Checks the person a VAWG record names in its three columns ({@code <x>_user_id}, {@code <x>_professional_id},
 * {@code <x>_name}): at most one is set, and a linked staff member or professional is in the role's assignee list.
 */
@Component
@RequiredArgsConstructor
public class AssigneeChecks {

    private final AssigneeService assigneeService;

    /**
     * 422 on {@code field} when more than one column is set, or none when {@code required}, or a linked
     * person can't be assigned in {@code role} at the pillar.
     */
    public void requirePerson(final String field, final AssigneeRole role, final int pillarId,
                              final Integer userId, final Integer professionalId, final String typedName, final boolean required) {
        requireOnePerson(field, userId, professionalId, typedName, required);
        requireAssignable(field, role, pillarId, userId, professionalId);
    }

    /** 422 on {@code field} when more than one column is set, or none when {@code required}. */
    public void requireOnePerson(final String field, final Integer userId, final Integer professionalId, final String typedName, final boolean required) {
        long set = Stream.of(userId, professionalId, typedName).filter(Objects::nonNull).count();
        if (set > 1) throw ValidationException.field(field, "Choose one person.");
        if (set == 0 && required) throw ValidationException.field(field, UserMessages.REQUIRED);
    }

    /** 422 on {@code field} when the linked staff member or professional can't be assigned in {@code role} at the pillar. */
    public void requireAssignable(final String field, final AssigneeRole role, final int pillarId, final Integer userId, final Integer professionalId) {
        if (userId != null) assigneeService.requireAssignable(field, pillarId, role, PersonKind.STAFF, userId);
        if (professionalId != null) assigneeService.requireAssignable(field, pillarId, role, PersonKind.PROFESSIONAL, professionalId);
    }
}

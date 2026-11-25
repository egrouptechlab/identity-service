package com.egroup.creawmerl.platform.people.model;

import com.egroup.creawmerl.platform.usermanagement.model.StaffServiceCode;

import java.util.List;

/**
 * A role a person can be assigned to on a record: facilitator, trainer, counsellor, advocate or
 * mediator. Each names the explicit staff services eligible for it. Which partner
 * professionals fit each role is decided in {@code AssigneeService}.
 */
public enum AssigneeRole {
    FACILITATOR(List.of(StaffServiceCode.FACILITATION, StaffServiceCode.TRAINING)),
    TRAINER(List.of(StaffServiceCode.TRAINING)),
    COUNSELLOR(List.of(StaffServiceCode.COUNSELLING)),
    ADVOCATE(List.of(StaffServiceCode.LEGAL)),
    MEDIATOR(List.of(StaffServiceCode.MEDIATION));

    private final List<StaffServiceCode> staffServices;

    AssigneeRole(final List<StaffServiceCode> staffServices) {
        this.staffServices = staffServices;
    }

    /** Services whose active staff providers in the pillar can be assigned in this role. */
    public List<StaffServiceCode> getStaffServices() {
        return staffServices;
    }
}

package com.egroup.creawmerl.platform.usermanagement.model;

import java.util.Set;

/** Approved organisational roles; professional eligibility is a separate service assignment. */
public final class RoleCodes {

    public static final String EXECUTIVE_DIRECTOR = "EXECUTIVE_DIRECTOR";
    public static final String DEPUTY_DIRECTOR = "DEPUTY_DIRECTOR";
    public static final String PROGRAM_COORDINATOR = "PROGRAM_COORDINATOR";
    public static final String MERL_LEAD = "MERL_LEAD";
    public static final String PILLAR_LEAD = "PILLAR_LEAD";
    public static final String PROGRAM_FIELD_OFFICER = "PROGRAM_FIELD_OFFICER";
    public static final String FINANCE_ADMIN_LEAD = "FINANCE_ADMIN_LEAD";
    public static final String COMMUNICATIONS = "COMMUNICATIONS";
    public static final String HR_LEAD = "HR_LEAD";
    public static final String SYSTEM_ADMIN = "SYSTEM_ADMIN";
    public static final String SYSTEM_SUPER_ADMIN = "SYSTEM_SUPER_ADMIN";
    public static final String EXTERNAL = "EXTERNAL";

    public static final Set<String> CANONICAL = Set.of(EXECUTIVE_DIRECTOR, DEPUTY_DIRECTOR, PROGRAM_COORDINATOR,
            MERL_LEAD, PILLAR_LEAD, PROGRAM_FIELD_OFFICER, FINANCE_ADMIN_LEAD, COMMUNICATIONS,
            HR_LEAD, SYSTEM_ADMIN, EXTERNAL);

    private RoleCodes() {
    }
}

package com.stride.identity.platform.audit;

import java.util.List;
import lombok.experimental.UtilityClass;

/** Values written to {@code audit_log.entity_type}: the table the audited row belongs to. */
@UtilityClass
public class AuditEntityType {

    public static final String ORGANISATION = "organisation";
    public static final String ORGANISATION_USER = "organisation_user";
    public static final String USER_ACCOUNT = "user_account";
    public static final String CURRENCY = "currency";
    public static final String COUNTRY = "country";
    public static final String ROLE = "role";

    /** Every value above, sorted, for the audit log's entity-type filter. */
    public static final List<String> ALL = List.of(COUNTRY, CURRENCY, ORGANISATION, ORGANISATION_USER, ROLE, USER_ACCOUNT);

}

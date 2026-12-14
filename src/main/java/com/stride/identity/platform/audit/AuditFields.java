package com.stride.identity.platform.audit;

import lombok.experimental.UtilityClass;

/**
 * Keys used inside {@code audit_log.old_values}/{@code new_values}. Writers and readers (for
 * example {@code MerchantAuditReader}) must use the same key, so both refer to these constants.
 */
@UtilityClass
public class AuditFields {

    public static final String ID = "id";
    public static final String STATUS = "status";
    public static final String KYB_STATUS = "kyb_status";
    public static final String RESULT = "result";
    public static final String LINK_ID = "link_id";
    public static final String DOCUMENT_ID = "document_id";
    public static final String CHECK_ID = "check_id";
    public static final String CLIENT_ID = "client_id";
    public static final String USER_ACCOUNT_ID = "user_account_id";
    public static final String ROLES = "roles";
    public static final String JOB_TITLE = "job_title";
    public static final String REASON = "reason";

}

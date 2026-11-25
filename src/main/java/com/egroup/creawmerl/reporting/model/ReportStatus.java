package com.egroup.creawmerl.reporting.model;

/** Report workflow values; overdue is derived rather than stored. */
public enum ReportStatus {
    PENDING,
    OVERDUE,
    SUBMITTED;

    public String value() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}

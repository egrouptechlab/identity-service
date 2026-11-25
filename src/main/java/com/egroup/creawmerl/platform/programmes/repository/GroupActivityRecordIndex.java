package com.egroup.creawmerl.platform.programmes.repository;

/** Database projection for paging sessions and attendance-sheet receipts together. */
public interface GroupActivityRecordIndex {
    Integer getSessionId();
    String getFormCode();
    String getClientId();
}

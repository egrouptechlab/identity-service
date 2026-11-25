package com.egroup.creawmerl.platform.documents.model;

/** Where an enrolment stands on a required document (mobile contract, Enrolments). */
public enum RequiredDocumentStatus {
    /** No document, one still to be uploaded, or a rejected one. */
    MISSING,
    /** Uploaded, not yet verified. */
    UPLOADED,
    VERIFIED
}

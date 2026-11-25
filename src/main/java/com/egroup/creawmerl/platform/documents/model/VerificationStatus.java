package com.egroup.creawmerl.platform.documents.model;

/** Where a document's file is ({@code document.verification_status}). */
public enum VerificationStatus {
    /** Captured in the field app; the file comes later. */
    PENDING_UPLOAD,
    /** The file is attached and awaits review. */
    UPLOADED,
    VERIFIED,
    REJECTED
}

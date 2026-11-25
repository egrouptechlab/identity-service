package com.egroup.creawmerl.platform.documents.model;

/**
 * The record a document belongs to ({@code document.owner_type}, {@code document_requirement.owner_type}):
 * the API's logical table names. A new owner adds its constant here.
 */
public enum DocumentOwnerType {
    PARTICIPANT,
    PARTICIPANT_STAGE_EVENT,
    LEGAL_CASE,
    MEDIATION_CASE,
    GRANT_APPLICATION,
    GRADUATION,
    ACTIVITY_SESSION,
    ACTIVITY_ATTENDANCE,
    ORGANISATION_ASSESSMENT,
    NARRATIVE_REPORT,
    GRANT_REPORT
}

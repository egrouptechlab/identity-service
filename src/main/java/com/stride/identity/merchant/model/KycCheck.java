package com.stride.identity.merchant.model;

import com.stride.identity.shared.persistence.StatusEntity;
import com.stride.identity.platform.reference.ActiveStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** {@code identity.sql}'s {@code kyc_check}: one KYB check on exactly one subject. */
@Entity
@Table(name = "kyc_check")
@Getter
@Setter
public class KycCheck extends StatusEntity<ActiveStatus> {
    @Column(name = "kyc_document_id")
    private Long kycDocumentId;
    @Column(name = "person_id")
    private Long personId;
    @Column(name = "organisation_id")
    private Long organisationId;
    @Column(name = "check_type")
    private String checkType;
    @Column(name = "provider", nullable = false)
    private String provider;
    @Column(name = "result", nullable = false)
    private String result;
    @Column(name = "note")
    private String note;
    @Column(name = "is_deleted", nullable = false)
    private boolean deleted;

    /** A new row starts {@code ACTIVE}. */
    public KycCheck() {
        setStatus(ActiveStatus.ACTIVE);
    }

    /** What this check is about: {@code ORGANISATION}, {@code PERSON} or {@code DOCUMENT}. */
    public KybSubjectType subjectType() {
        if (organisationId != null) return KybSubjectType.ORGANISATION;
        return personId != null ? KybSubjectType.PERSON : KybSubjectType.DOCUMENT;
    }

    /** The id of the organisation, person or document this check is about. */
    public Long subjectId() {
        if (organisationId != null) return organisationId;
        return personId != null ? personId : kycDocumentId;
    }
}

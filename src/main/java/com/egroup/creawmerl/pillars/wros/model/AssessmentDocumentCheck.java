package com.egroup.creawmerl.pillars.wros.model;

import com.egroup.creawmerl.platform.audit.write.AuditEntityListener;
import com.egroup.creawmerl.shared.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "wros_assessment_document_checks")
@Getter
@Setter
public class AssessmentDocumentCheck extends BaseEntity {

    public static final String TABLE = "assessment_document_check";

    @Column(name = "assessment_id", updatable = false)
    private Integer assessmentId;

    @Column(name = "document_name")
    private String documentName;

    @Column(name = "document_check_status")
    private String documentCheckStatus = "not_obtained";

    @Column(name = "document_id")
    private Integer documentId;

    @Column(name = "notes")
    private String notes;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}

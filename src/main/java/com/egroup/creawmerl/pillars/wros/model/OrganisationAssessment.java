package com.egroup.creawmerl.pillars.wros.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.egroup.creawmerl.platform.audit.write.AuditEntityListener;
import com.egroup.creawmerl.shared.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "wros_assessments")
@Getter
@Setter
public class OrganisationAssessment extends BaseEntity {

    public static final String TABLE = "organisation_assessment";

    @Column(name = "organisation_id", updatable = false)
    private Integer organisationId;

    @Column(name = "instrument_id", updatable = false)
    private Integer instrumentId;

    @Column(name = "donor_id")
    private Integer donorId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "respondent_names")
    private JsonNode respondentNames;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "section_comments")
    private JsonNode sectionComments;

    @Column(name = "proposed_recommendation")
    private String proposedRecommendation;

    @Column(name = "overall_recommendation")
    private String overallRecommendation;

    @Column(name = "recorded_by")
    private Integer recordedBy;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}

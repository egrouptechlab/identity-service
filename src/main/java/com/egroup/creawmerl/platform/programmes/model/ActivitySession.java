package com.egroup.creawmerl.platform.programmes.model;

import com.egroup.creawmerl.platform.audit.write.AuditEntityListener;
import com.egroup.creawmerl.shared.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDate;

@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "activity_session")
@Getter
@Setter
public class ActivitySession extends BaseEntity {

    public static final String TABLE = "activity_session";

    @Column(name = "pillar_id", updatable = false)
    private Integer pillarId;

    @Column(name = "enrollment_id", updatable = false)
    private Integer enrollmentId;

    @Column(name = "activity_type_id")
    private Integer activityTypeId;

    @Column(name = "activity_topic_id")
    private Integer activityTopicId;

    @Column(name = "session_date")
    private LocalDate sessionDate;

    private String venue;

    @Column(name = "content_summary")
    private String contentSummary;

    @Column(name = "facilitator_user_id")
    private Integer facilitatorUserId;

    @Column(name = "facilitator_professional_id")
    private Integer facilitatorProfessionalId;

    private String notes;

    @Column(name = "group_id", updatable = false)
    private Integer groupId;

    @Column(name = "client_id", columnDefinition = "CHAR(36)", updatable = false)
    private String clientId;

    @Column(name = "training_module_code")
    private String trainingModuleCode;

    @Column(name = "training_topic_code")
    private String trainingTopicCode;

    @Column(name = "duration_code")
    private String durationCode;

    @Column(name = "referrals_made")
    private Boolean referralsMade;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}

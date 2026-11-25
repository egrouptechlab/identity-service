package com.egroup.creawmerl.pillars.vawg.model;

import com.egroup.creawmerl.platform.audit.write.AuditEntityListener;
import com.egroup.creawmerl.shared.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

/**
 * A counselling session with a VAWG survivor: the {@code vawg_counselling_sessions} table. The server numbers
 * them per enrolment. At most one counsellor: a staff member, a partner professional, or a name typed in the app.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "vawg_counselling_sessions")
@Getter
@Setter
public class CounsellingSession extends BaseEntity {

    /** Logical table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "counselling_session";

    @Column(name = "enrollment_id", updatable = false)
    private Integer enrollmentId;

    @Column(name = "session_no", updatable = false)
    private Integer sessionNo;

    @Column(name = "session_date")
    private LocalDate sessionDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "session_type")
    private CounsellingSessionType sessionType;

    @Column(name = "counsellor_professional_id")
    private Integer counsellorProfessionalId;

    @Column(name = "counsellor_user_id")
    private Integer counsellorUserId;

    /** Typed in the app when the counsellor isn't a user or a partner professional. */
    @Column(name = "counsellor_name")
    private String counsellorName;

    @Column(name = "notes")
    private String notes;

    /** The app's {@code clientId}, so a replayed record finds the same row. */
    @Column(name = "client_id", columnDefinition = "CHAR(36)", updatable = false)
    private String clientId;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}

package com.egroup.creawmerl.platform.programmes.model;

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
@Table(name = "activity_attendance")
@Getter
@Setter
public class ActivityAttendance extends BaseEntity {

    public static final String TABLE = "activity_attendance";

    @Column(name = "session_id", updatable = false)
    private Integer sessionId;

    @Column(name = "participant_id", updatable = false)
    private Integer participantId;

    @Column(name = "group_member_id", updatable = false)
    private Integer groupMemberId;

    @Column(name = "attendee_name")
    private String attendeeName;

    @Column(name = "source_client_id", columnDefinition = "CHAR(36)", updatable = false)
    private String sourceClientId;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}

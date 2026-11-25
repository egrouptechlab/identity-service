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

/** Historical membership retains its identity when the member leaves. */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "programme_group_member")
@Getter
@Setter
public class ProgrammeGroupMember extends BaseEntity {

    public static final String TABLE = "programme_group_member";

    @Column(name = "group_id", updatable = false)
    private Integer groupId;

    @Column(name = "participant_id", updatable = false)
    private Integer participantId;

    @Column(name = "member_name")
    private String memberName;

    @Column(name = "joined_on")
    private LocalDate joinedOn;

    @Column(name = "left_on")
    private LocalDate leftOn;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}

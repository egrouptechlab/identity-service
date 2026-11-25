package com.egroup.creawmerl.platform.pillar.model;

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

/**
 * A CREAW programme pillar (VAWG, WEE, SRHR, LEADERSHIP, WROS): the {@code pillar}
 * table. {@code code} is fixed after create. Other modules read pillars through {@code PillarService}.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "pillar")
@Getter
@Setter
public class Pillar extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "pillar";

    @Column(name = "code", updatable = false)
    private String code;

    @Column(name = "name")
    private String name;

    @Column(name = "focus_description")
    private String focusDescription;

    @Column(name = "lead_user_id")
    private Integer leadUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "stage_display")
    private StageDisplay stageDisplay = StageDisplay.COMPACT;

    @Column(name = "service_path_list")
    private String servicePathList;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}

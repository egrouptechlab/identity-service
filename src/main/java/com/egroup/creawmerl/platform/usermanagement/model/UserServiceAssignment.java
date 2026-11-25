package com.egroup.creawmerl.platform.usermanagement.model;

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

@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "user_service_assignment")
@Getter
@Setter
public class UserServiceAssignment extends BaseEntity {

    public static final String TABLE = "user_service_assignment";

    @Column(name = "user_id", updatable = false)
    private Integer userId;

    @Column(name = "pillar_id", updatable = false)
    private Integer pillarId;

    @Enumerated(EnumType.STRING)
    @Column(name = "service_code", updatable = false)
    private StaffServiceCode serviceCode;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}

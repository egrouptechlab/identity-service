package com.egroup.creawmerl.platform.projects.model;

import com.egroup.creawmerl.platform.audit.write.AuditEntityListener;
import com.egroup.creawmerl.shared.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

/** A pillar's funded programme of work: the {@code project} table. Internal referrals and grants point to it. */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "project")
@Getter
@Setter
public class Project extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "project";

    @Column(name = "pillar_id")
    private Integer pillarId;

    @Column(name = "name")
    private String name;

    @Column(name = "notes")
    private String notes;

    @Column(name = "donor_id")
    private Integer donorId;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}

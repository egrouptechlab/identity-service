package com.egroup.creawmerl.platform.documents.model;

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
 * A document a form asks for: the {@code document_requirement} table. {@code pillarId == null}
 * applies to every pillar.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "document_requirement")
@Getter
@Setter
public class DocumentRequirement extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "document_requirement";

    @Column(name = "pillar_id")
    private Integer pillarId;

    /** App form code, or {@code REGISTRATION} / {@code ENROLMENT} for those screens. */
    @Column(name = "form_code")
    private String formCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "owner_type")
    private DocumentOwnerType ownerType;

    @Column(name = "document_type")
    private String documentType;

    @Column(name = "is_required")
    private boolean required;

    @Column(name = "can_defer")
    private boolean canDefer;

    @Column(name = "sort_order")
    private int sortOrder;

    @Column(name = "description")
    private String description;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}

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

import java.time.Instant;

/**
 * A document's metadata: the {@code document} table. The file itself isn't stored here: until file
 * storage is decided, {@code file_url} is the URL the client gives. {@code participant_id} is set
 * whenever there is a participant, so deleting the participant removes their documents.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "document")
@Getter
@Setter
public class Document extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "document";

    @Enumerated(EnumType.STRING)
    @Column(name = "owner_type", updatable = false)
    private DocumentOwnerType ownerType;

    @Column(name = "owner_id", updatable = false)
    private Integer ownerId;

    @Column(name = "participant_id", updatable = false)
    private Integer participantId;

    /** An UPPER_SNAKE code, as {@code document_requirement.document_type}. */
    @Column(name = "document_type")
    private String documentType;

    @Column(name = "file_url")
    private String fileUrl;

    @Column(name = "page_count")
    private Integer pageCount;

    /** Captured in the app to be added later on the portal. */
    @Column(name = "is_deferred")
    private boolean deferred;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status")
    private VerificationStatus verificationStatus = VerificationStatus.UPLOADED;

    @Column(name = "captured_by")
    private Integer capturedBy;

    @Column(name = "verified_by")
    private Integer verifiedBy;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}

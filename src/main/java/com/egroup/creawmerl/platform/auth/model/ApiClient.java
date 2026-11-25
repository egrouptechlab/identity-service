package com.egroup.creawmerl.platform.auth.model;

import com.egroup.creawmerl.platform.audit.write.AuditEntityListener;
import com.egroup.creawmerl.shared.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * A third-party system that signs in with a client key and secret instead of a password and a code: the
 * {@code api_client} table. Its permissions are its service account's roles ({@code user_id}); audit rows of
 * its writes name that account as {@code performed_by}. Only the BCrypt hash of the secret is stored.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "api_client")
@Getter
@Setter
public class ApiClient extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "api_client";

    /** The public identifier the third party sends, such as {@code ck_channels}. */
    @Column(name = "client_key", updatable = false)
    private String clientKey;

    @Column(name = "secret_hash")
    private String secretHash;

    @Column(name = "user_id", updatable = false)
    private Integer userId;

    @Column(name = "name")
    private String name;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}

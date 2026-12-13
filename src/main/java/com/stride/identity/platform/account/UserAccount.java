package com.stride.identity.platform.account;

import com.stride.identity.platform.reference.StatusCodes;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.SQLRestriction;

/**
 * `identity.sql`'s `user_account` table. Only the columns the username/password sign-in flow needs
 * are mapped here. A soft-deleted row ({@code is_deleted = 1}) is filtered out at the SQL level, so
 * it is simply invisible to {@link com.stride.identity.platform.account.UserAccountRepository
 * #findByUsername}, the same as an unknown username.
 */
@Entity
@Table(name = "user_account")
@SQLRestriction("is_deleted = 0")
@Getter
@Setter
@NoArgsConstructor
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @jakarta.persistence.Version
    @Column(name = "version_number", nullable = false)
    private long versionNumber;

    @Column(name = "user_type", nullable = false)
    private String userType;

    @Column(name = "person_id", nullable = false)
    private Long personId;

    @Column(name = "username")
    private String username;

    @Column(name = "password_hash")
    private String passwordHash;

    @Column(name = "pin_hash")
    private String pinHash;

    @Column(name = "password_change_required", nullable = false)
    private boolean passwordChangeRequired;

    @Column(name = "mfa_enabled", nullable = false)
    private boolean mfaEnabled;

    @Column(name = "mfa_secret")
    private byte[] mfaSecret;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "status_description")
    private String statusDescription;

    @Column(name = "created_at")
    private java.time.Instant createdAt;

    @Column(name = "updated_at")
    private java.time.Instant updatedAt;

    /** Only an {@code ACTIVE} account may sign in. */
    public boolean canSignIn() {
        return StatusCodes.ACTIVE.equals(status);
    }

    /** Roles and permissions apply only to an active account that has set its own password. */
    public boolean canUseRoles() {
        return canSignIn() && !passwordChangeRequired;
    }
}

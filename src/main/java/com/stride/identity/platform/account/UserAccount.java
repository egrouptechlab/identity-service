package com.stride.identity.platform.account;

import com.stride.identity.shared.persistence.StatusEntity;
import com.stride.identity.platform.reference.AccountStatus;
import com.stride.identity.merchant.model.MerchantCodes;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.SQLRestriction;

/**
 * {@code identity.sql}'s {@code user_account} table: one sign-in account of a person, for the back
 * office ({@code STAFF}), a merchant or a customer. A soft-deleted row ({@code is_deleted = 1}) is
 * filtered out at the SQL level, so it is invisible to every query, the same as an unknown username.
 */
@Entity
@Table(name = "user_account")
@SQLRestriction("is_deleted = 0")
@Getter
@Setter
@NoArgsConstructor
public class UserAccount extends StatusEntity<AccountStatus> {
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

    /** Only an {@code ACTIVE} account may sign in. */
    public boolean canSignIn() {
        return getStatus() == AccountStatus.ACTIVE;
    }

    /** A back-office (staff) account, which signs in with a password and then a code. */
    public boolean isBackOffice() {
        return AccountCodes.BACK_OFFICE_USER_TYPE.equals(userType);
    }

    /** A merchant account, which signs in with its merchant's own portal workspace. */
    public boolean isMerchant() {
        return MerchantCodes.MERCHANT_ROLE.equals(userType);
    }

    /** Roles and permissions apply only to an active account that has set its own password. */
    public boolean canUseRoles() {
        return canSignIn() && !passwordChangeRequired;
    }
}

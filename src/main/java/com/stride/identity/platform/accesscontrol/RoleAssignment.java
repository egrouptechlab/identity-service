package com.stride.identity.platform.accesscontrol;

import com.stride.identity.shared.persistence.StatusEntity;
import com.stride.identity.platform.reference.ActiveStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * Role assignment: global when organisationId is null (back-office users), otherwise scoped to that merchant.
 */
@Entity
@Table(name = "role_assignment")
@Getter
@Setter
public class RoleAssignment extends StatusEntity<ActiveStatus> {
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "role_id", nullable = false)
    private Role role;

    @Column(name = "user_account_id")
    private Long userAccountId;

    @Column(name = "api_client_id")
    private Long apiClientId;

    @Column(name = "organisation_id")
    private Long organisationId;

    @Column(name = "is_deleted")
    private boolean deleted;

    /** A new row starts {@code ACTIVE}. */
    public RoleAssignment() {
        setStatus(ActiveStatus.ACTIVE);
    }

    /** {@code true} for a platform-wide role (no merchant). */
    public boolean isGlobal() {
        return organisationId == null;
    }
}

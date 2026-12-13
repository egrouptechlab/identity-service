package com.stride.identity.platform.organisation;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/**
 * Merchant-specific membership for a user account. Its independent status, roles, and version
 * allow access to be changed at one merchant without changing the account's other memberships.
 */
@Entity
@Table(name = "organisation_user")
@Getter @Setter
public class OrganisationUser {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Version @Column(name = "version_number", nullable = false) private long versionNumber;
    @Column(name = "organisation_id", nullable = false) private Long organisationId;
    @Column(name = "user_account_id", nullable = false) private Long userAccountId;
    @Column(name = "job_title") private String jobTitle;
    @Column(name = "status", nullable = false) private String status;
    @Column(name = "status_description") private String statusDescription;
    @Column(name = "is_deleted", nullable = false) private boolean deleted;
    @Column(name = "created_at") private java.time.Instant createdAt;
    @Column(name = "updated_at") private java.time.Instant updatedAt;
}

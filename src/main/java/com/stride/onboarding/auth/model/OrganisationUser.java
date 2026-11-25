package com.stride.onboarding.auth.model;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity(name = "OnboardingOrganisationUser")
@Table(name = "organisation_user")
@Getter @Setter
public class OrganisationUser {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "organisation_id", nullable = false) private Long organisationId;
    @Column(name = "user_account_id", nullable = false) private Long userAccountId;
    @Column(name = "job_title") private String jobTitle;
    @Column(name = "status", nullable = false) private String status;
    @Column(name = "status_description") private String statusDescription;
    @Column(name = "is_deleted", nullable = false) private boolean deleted;
    @Column(name = "created_at") private java.time.Instant createdAt;
    @Column(name = "updated_at") private java.time.Instant updatedAt;
}

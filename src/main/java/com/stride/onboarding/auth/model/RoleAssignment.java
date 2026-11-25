package com.stride.onboarding.auth.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Role assignment, scoped to a merchant when organisationId is present (migration V4).
 */
@Entity(name = "OnboardingRoleAssignment")
@Table(name = "role_assignment")
@Getter
@Setter
@NoArgsConstructor
public class RoleAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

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
}

package com.stride.identity.platform.organisation;

import com.stride.identity.shared.persistence.StatusEntity;
import com.stride.identity.platform.reference.ActiveStatus;
import com.stride.identity.platform.person.Person;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** A soft-deletable link assigning a person a relationship and optional position at an organisation. */
@Entity
@Table(name = "organisation_person")
@Getter
@Setter
public class OrganisationPerson extends StatusEntity<ActiveStatus> {
    @Column(name = "organisation_id", nullable = false)
    private Long organisationId;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "person_id", nullable = false)
    private Person person;
    @Column(name = "relationship", nullable = false)
    private String relationship;
    @Column(name = "position_title")
    private String positionTitle;
    @Column(name = "is_deleted", nullable = false)
    private boolean deleted;

    /** A new row starts {@code ACTIVE}. */
    public OrganisationPerson() {
        setStatus(ActiveStatus.ACTIVE);
    }
}

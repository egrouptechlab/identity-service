package com.egroup.creawmerl.platform.people.model;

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

import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A person outside CREAW who serves participants (a counsellor, an advocate, a trainer): the
 * {@code partner_professional} table. Records name them through the assignee lists.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "partner_professional")
@Getter
@Setter
public class PartnerProfessional extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "partner_professional";

    @Column(name = "first_name")
    private String firstName;

    @Column(name = "middle_name")
    private String middleName;

    @Column(name = "last_name")
    private String lastName;

    @Enumerated(EnumType.STRING)
    @Column(name = "profession_type")
    private ProfessionType professionType;

    @Column(name = "service_description")
    private String serviceDescription;

    @Column(name = "affiliated_institution_id")
    private Integer affiliatedInstitutionId;

    @Column(name = "phone_number")
    private String phoneNumber;

    @Column(name = "email")
    private String email;

    @Column(name = "notes")
    private String notes;

    @Column(name = "organisation_name")
    private String organisationName;

    @Column(name = "title")
    private String title;

    @Column(name = "county_id")
    private Integer countyId;

    /** First, middle and last name, skipping blanks. */
    public String getFullName() {
        return Stream.of(firstName, middleName, lastName)
                .filter(Objects::nonNull)
                .filter(part -> !part.isBlank())
                .collect(Collectors.joining(" "));
    }

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}

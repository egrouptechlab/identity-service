package com.egroup.creawmerl.platform.participants.model;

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
import java.time.LocalDate;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A person CREAW serves, registered once for the whole organisation and then enrolled in pillars:
 * the {@code participant} table. Phone, ID number, names and date of birth are personal data; the
 * audit log keeps them in full for AUDIT_READ holders, and a VAWG survivor's record must never be visible outside VAWG.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "participant")
@Getter
@Setter
public class Participant extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "participant";

    /** The app's {@code clientId} for the registration, so a replayed request finds the same row. */
    @Column(name = "sync_ref", updatable = false)
    private String syncRef;

    /** The display id, {@code C-} followed by 11011400 + {@code id}, set right after the insert. */
    @Column(name = "creaw_id")
    private String creawId;

    @Column(name = "first_name")
    private String firstName;

    @Column(name = "middle_name")
    private String middleName;

    @Column(name = "last_name")
    private String lastName;

    @Column(name = "id_number")
    private String idNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "id_number_type")
    private IdType idNumberType;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Enumerated(EnumType.STRING)
    @Column(name = "age_bracket")
    private AgeBracket ageBracket;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender")
    private Gender gender;

    @Column(name = "phone_number")
    private String phoneNumber;

    @Column(name = "ward_id")
    private Integer wardId;

    @Column(name = "is_person_with_disability")
    private boolean personWithDisability;

    @Column(name = "is_refugee")
    private boolean refugee;

    @Column(name = "is_consent_given")
    private boolean consentGiven;

    @Column(name = "consent_captured_at")
    private Instant consentCapturedAt;

    @Column(name = "remarks")
    private String remarks;

    /** When the registration happened on the device; for portal registrations, when it was saved. */
    @Column(name = "registered_at", updatable = false)
    private Instant registeredAt;

    @Column(name = "registered_by", updatable = false)
    private Integer registeredBy;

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

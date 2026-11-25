package com.egroup.creawmerl.platform.usermanagement.model;

import com.egroup.creawmerl.platform.audit.write.AuditEntityListener;
import com.egroup.creawmerl.shared.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A staff account: the {@code user} table. {@code passwordHash} never leaves the service; it is
 * not part of any DTO, response, audit state or log line.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "`user`")
@Getter
@Setter
public class User extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "user";

    @Column(name = "first_name")
    private String firstName;

    @Column(name = "middle_name")
    private String middleName;

    @Column(name = "last_name")
    private String lastName;

    /** Unique ignoring case; retired users keep theirs reserved. */
    @Column(name = "username")
    private String username;

    @Column(name = "password_hash")
    private String passwordHash;

    @Column(name = "phone_number")
    private String phoneNumber;

    /** Unique ignoring case when set; also the identifier for password reset. */
    @Column(name = "email")
    private String email;

    @Column(name = "title")
    private String title;

    @Column(name = "offline_saving_allowed")
    private boolean offlineSavingAllowed;

    @Column(name = "password_change_required")
    private boolean passwordChangeRequired;

    /**
     * Active or invited, and not deleted: can sign in, or will once a password is set. Invited users
     * can be given roles, so their access is ready when they first sign in.
     */
    public boolean isEnabled() {
        return !isDeleted() && !UserStatus.INACTIVE.name().equals(getStatus());
    }

    /** First, middle and last name, as the contract's {@code <x>_name} fields show a person. */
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

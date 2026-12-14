package com.stride.identity.platform.person;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Shared identity and contact details for an individual linked to a customer, merchant, or user
 * account. KYC identifiers and contact data live here so modules can reuse one person record.
 */
@Entity
@Table(name = "person")
@Getter @Setter @NoArgsConstructor
public class Person {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "first_name", nullable = false)
    private String firstName;
    @Column(name = "middle_name")
    private String middleName;
    @Column(name = "last_name", nullable = false)
    private String lastName;
    @Column(name = "id_type")
    private String idType;
    @Column(name = "id_number")
    private String idNumber;
    @Column(name = "id_country_code")
    private String idCountryCode;
    @Column(name = "phone_number")
    private String phoneNumber;
    @Column(name = "email")
    private String email;
    @Column(name = "is_deleted", nullable = false)
    private boolean deleted;

    /** "First Last", as shown wherever a person is named. */
    public String fullName() {
        return firstName + " " + lastName;
    }
}

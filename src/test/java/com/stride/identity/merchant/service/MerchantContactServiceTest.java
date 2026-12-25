package com.stride.identity.merchant.service;

import com.stride.identity.merchant.dto.MerchantCaptureRequest;
import com.stride.identity.merchant.mapper.MerchantAddressMapper;
import com.stride.identity.merchant.mapper.MerchantPersonMapper;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.organisation.OrganisationAddress;
import com.stride.identity.platform.organisation.OrganisationAddressRepository;
import com.stride.identity.platform.organisation.OrganisationPersonRepository;
import com.stride.identity.platform.organisation.OrganisationRepository;
import com.stride.identity.platform.person.PersonService;
import com.stride.identity.platform.reference.Country;
import com.stride.identity.platform.reference.CountryRepository;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.platform.security.PrincipalType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MerchantContactServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-21T16:00:00Z");

    @Mock
    MerchantLookup merchantLookup;
    @Mock
    OrganisationRepository organisations;
    @Mock
    OrganisationAddressRepository addresses;
    @Mock
    OrganisationPersonRepository people;
    @Mock
    PersonService personService;
    @Mock
    CountryRepository countries;
    @Mock
    MerchantProfileService profiles;
    @Mock
    MerchantPersonMapper personMapper;
    @Mock
    AuditWriter audit;
    MerchantContactService service;

    @BeforeEach
    void setUp() {
        service = new MerchantContactService(merchantLookup, organisations, addresses, people, personService, countries,
                profiles, new MerchantAddressMapper(), personMapper, audit, Clock.fixed(NOW, ZoneOffset.UTC));
        when(merchantLookup.require(12L)).thenReturn(new Organisation());
        when(countries.findByCountryCodeAndDeletedFalse("KE")).thenReturn(Optional.of(new Country()));
        when(addresses.saveAndFlush(any())).thenAnswer(call -> {
            OrganisationAddress saved = call.getArgument(0);
            if (saved.getId() == null) saved.setId(99L);
            return saved;
        });
    }

    /** A second row of the same type breaks the unique key on (organisation_id, address_type). */
    @Test
    void savingAnExistingAddressTypeUpdatesItsRow() {
        OrganisationAddress operating = address(41L, "OPERATING", "Nakuru");
        operating.setPostalCode("20100");
        OrganisationAddress registered = address(40L, "REGISTERED", "Nairobi");
        when(addresses.findByOrganisationIdAndDeletedFalseOrderByIdAsc(12L)).thenReturn(List.of(registered, operating));

        service.saveAddress(12, request("OPERATING", "Kisumu"), actor());

        OrganisationAddress saved = savedAddress();
        assertThat(saved).isSameAs(operating);
        assertThat(saved.isDeleted()).isFalse();
        assertThat(saved.getCity()).isEqualTo("Kisumu");
        assertThat(saved.getPostalCode()).isNull();
        assertThat(saved.getUpdatedAt()).isEqualTo(NOW);
        assertThat(registered.getCity()).isEqualTo("Nairobi");
    }

    @Test
    void savingANewAddressTypeAddsARow() {
        when(addresses.findByOrganisationIdAndDeletedFalseOrderByIdAsc(12L)).thenReturn(List.of(address(40L, "REGISTERED", "Nairobi")));

        service.saveAddress(12, request("OPERATING", "Kisumu"), actor());

        OrganisationAddress saved = savedAddress();
        assertThat(saved.getId()).isEqualTo(99L);
        assertThat(saved.getOrganisationId()).isEqualTo(12L);
        assertThat(saved.getAddressType()).isEqualTo("OPERATING");
        assertThat(saved.getCity()).isEqualTo("Kisumu");
    }

    private OrganisationAddress savedAddress() {
        ArgumentCaptor<OrganisationAddress> saved = ArgumentCaptor.forClass(OrganisationAddress.class);
        verify(addresses).saveAndFlush(saved.capture());
        return saved.getValue();
    }

    private static OrganisationAddress address(long id, String type, String city) {
        OrganisationAddress address = new OrganisationAddress();
        address.setId(id);
        address.setOrganisationId(12L);
        address.setAddressType(type);
        address.setCity(city);
        return address;
    }

    private static MerchantCaptureRequest.Address request(String type, String city) {
        return MerchantCaptureRequest.Address.builder().addressType(type).addressLine1("2 QA Road").city(city).countryCode("KE").build();
    }

    private static AccessSession actor() {
        return new AccessSession(PrincipalType.USER, 7, "family");
    }
}

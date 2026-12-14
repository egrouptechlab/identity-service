package com.stride.identity.merchant.service;

import com.stride.identity.platform.person.PersonMapper;
import com.stride.identity.platform.person.PersonService;

import com.stride.identity.merchant.dto.MerchantCaptureRequest;
import com.stride.identity.merchant.mapper.MerchantAddressMapper;
import com.stride.identity.merchant.mapper.MerchantMapper;
import com.stride.identity.merchant.mapper.MerchantPersonMapper;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.organisation.OrganisationRepository;
import com.stride.identity.platform.reference.ProductRepository;
import com.stride.identity.platform.organisation.OrganisationPersonRepository;
import com.stride.identity.platform.person.PersonRepository;
import com.stride.identity.platform.organisation.OrganisationAddressRepository;
import com.stride.identity.platform.organisation.OrganisationProductRepository;
import com.stride.identity.platform.reference.CountryRepository;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.merchant.exception.DuplicateMerchantException;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.platform.reference.Country;
import com.stride.identity.platform.security.AccessSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.time.Clock;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MerchantCaptureServiceTest {
    @Mock OrganisationRepository organisations;
    @Mock OrganisationAddressRepository addresses;
    @Mock OrganisationPersonRepository links;
    @Mock PersonRepository people;
    @Mock OrganisationProductRepository organisationProducts;
    @Mock CountryRepository countries;
    @Mock ProductRepository products;
    @Mock MerchantProfileService profiles;
    @Mock AuditWriter audit;
    @Mock MerchantSyncService merchantSyncService;
    MerchantCaptureService service;

    @BeforeEach
    void setUp() {
        service = new MerchantCaptureService(organisations, addresses, links, new PersonService(people, new PersonMapper()),
                organisationProducts, countries, products, profiles, new MerchantMapper(), new MerchantAddressMapper(),
                new MerchantPersonMapper(), audit, merchantSyncService, Clock.systemUTC());
    }

    private static MerchantCaptureRequest request(List<MerchantCaptureRequest.Address> addresses) {
        return MerchantCaptureRequest.builder().legalName("Acme Limited").tradingName("Acme").organisationType("PRIVATE_COMPANY").registrationNumber("PVT-1").countryCode("KE").addresses(addresses).people(List.of(MerchantCaptureRequest.Person.builder().relationship("DIRECTOR").firstName("Jane").lastName("Doe").build())).build();
    }

    private static MerchantCaptureRequest.Address address() {
        return MerchantCaptureRequest.Address.builder().addressType("REGISTERED").addressLine1("Main Street").city("Nairobi").countryCode("KE").build();
    }

    private static AccessSession actor() {
        return new AccessSession(AccessSession.PrincipalType.USER, 7, "family");
    }

    @Test
    void rejectsRepeatedAddressTypeBeforeAnyDatabaseWrite() {
        assertThatThrownBy(() -> service.create(request(List.of(address(), address())), actor()))
                .isInstanceOf(ValidationException.class);
        verifyNoInteractions(organisations, addresses, links, people, organisationProducts, audit, merchantSyncService);
    }

    @Test
    void namesTheIndexedBodyPathOfAnInvalidPersonOrAddress() throws Exception {
        MerchantCaptureRequest.Person director = MerchantCaptureRequest.Person.builder().relationship("DIRECTOR")
                .firstName("Jane").lastName("Doe").build();
        MerchantCaptureRequest.Person unknown = MerchantCaptureRequest.Person.builder().relationship("COUSIN")
                .firstName("John").lastName("Doe").build();
        MerchantCaptureRequest badPerson = MerchantCaptureRequest.builder().legalName("Acme Limited").organisationType("PRIVATE_COMPANY")
                .registrationNumber("PVT-1").countryCode("KE").addresses(List.of(address())).people(List.of(director, unknown)).build();

        assertThatThrownBy(() -> service.create(badPerson, actor()))
                .isInstanceOfSatisfying(ValidationException.class, e -> org.assertj.core.api.Assertions.assertThat(e.getErrors())
                        .extracting(com.stride.identity.shared.dto.FieldErrorDto::field).containsExactly("people.1.relationship"));

        Country country = new Country();
        Field id = Country.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(country, 1L);
        when(countries.findByCountryCodeAndDeletedFalse("KE")).thenReturn(Optional.of(country));
        when(countries.findByCountryCodeAndDeletedFalse("ZZ")).thenReturn(Optional.empty());
        when(products.findByCodeAndDeletedFalse(any())).thenReturn(Optional.of(new com.stride.identity.platform.reference.Product()));
        when(organisations.saveAndFlush(any())).thenAnswer(call -> {
            Organisation saved = call.getArgument(0);
            saved.setId(5L);
            return saved;
        });
        MerchantCaptureRequest.Address foreign = MerchantCaptureRequest.Address.builder().addressType("POSTAL")
                .addressLine1("PO Box 1").city("Nairobi").countryCode("ZZ").build();

        assertThatThrownBy(() -> service.create(request(List.of(address(), foreign)), actor()))
                .isInstanceOfSatisfying(ValidationException.class, e -> org.assertj.core.api.Assertions.assertThat(e.getErrors())
                        .extracting(com.stride.identity.shared.dto.FieldErrorDto::field).containsExactly("addresses.1.countryCode"));
    }

    @Test
    void duplicateRegistrationReturnsExistingMerchantIdBeforeWrite() throws Exception {
        Country country = new Country();
        Field id = Country.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(country, 1L);
        Organisation existing = new Organisation();
        existing.setId(91L);
        when(countries.findByCountryCodeAndDeletedFalse("KE")).thenReturn(Optional.of(country));
        when(organisations.findFirstByCountry_IdAndRegistrationNumberAndDeletedFalse(1L, "PVT-1"))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.create(request(List.of(address())), actor()))
                .isInstanceOf(DuplicateMerchantException.class)
                .satisfies(e -> org.assertj.core.api.Assertions.assertThat(((DuplicateMerchantException) e).getExistingId()).isEqualTo(91L));
        verify(organisations, never()).save(any());
        verifyNoInteractions(audit, merchantSyncService);
    }
}

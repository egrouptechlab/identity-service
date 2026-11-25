package com.stride.onboarding.merchant.service;

import com.stride.onboarding.merchant.dto.MerchantCaptureRequest;
import com.stride.onboarding.merchant.mapper.MerchantAddressMapper;
import com.stride.onboarding.merchant.mapper.MerchantMapper;
import com.stride.onboarding.merchant.mapper.MerchantPersonMapper;
import com.stride.onboarding.merchant.model.Organisation;
import com.stride.onboarding.merchant.repository.*;
import com.stride.onboarding.shared.audit.AuditWriter;
import com.stride.onboarding.shared.exception.DuplicateMerchantException;
import com.stride.onboarding.shared.exception.ValidationException;
import com.stride.onboarding.shared.model.Country;
import com.stride.onboarding.shared.dto.AccessSession;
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
    MerchantCaptureService service;

    @BeforeEach
    void setUp() {
        var personMapper = new MerchantPersonMapper();
        service = new MerchantCaptureService(organisations, addresses, links, new PersonService(people, personMapper),
                organisationProducts, countries, products, profiles, new MerchantMapper(), new MerchantAddressMapper(), personMapper,
                audit, Clock.systemUTC());
    }

    private static MerchantCaptureRequest request(List<MerchantCaptureRequest.Address> addresses) {
        return new MerchantCaptureRequest("Acme Limited", "Acme", "PRIVATE_COMPANY", "PVT-1", null,
                null, null, null, "KE", addresses,
                List.of(new MerchantCaptureRequest.Person("DIRECTOR", null, "Jane", null, "Doe", null, null, null, null)));
    }

    private static MerchantCaptureRequest.Address address() {
        return new MerchantCaptureRequest.Address("REGISTERED", "Main Street", null, "Nairobi", null, null, "KE");
    }

    private static AccessSession actor() {
        return new AccessSession(AccessSession.PrincipalType.USER, 7, "family");
    }

    @Test
    void rejectsRepeatedAddressTypeBeforeAnyDatabaseWrite() {
        assertThatThrownBy(() -> service.create(request(List.of(address(), address())), actor()))
                .isInstanceOf(ValidationException.class);
        verifyNoInteractions(organisations, addresses, links, people, organisationProducts, audit);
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
        verifyNoInteractions(audit);
    }
}

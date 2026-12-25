package com.stride.identity.merchant.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.reference.Country;
import com.stride.identity.platform.reference.CountryRepository;
import com.stride.identity.platform.reference.OrganisationStatus;
import com.stride.identity.platform.organisation.OrganisationRepository;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.shared.exception.ErrorCode;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.platform.security.PrincipalType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import java.time.Clock;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MerchantUpdateServiceTest {
    @Mock
    OrganisationRepository organisations;
    @Mock
    CountryRepository countries;
    @Mock
    MerchantProfileService profiles;
    @Mock
    AuditWriter audit;
    @Mock
    MerchantSyncService merchantSyncService;
    MerchantUpdateService service;
    ObjectMapper mapper = new ObjectMapper();
    AccessSession actor = new AccessSession(PrincipalType.USER, 7, "family");

    @BeforeEach
    void setUp() { service = new MerchantUpdateService(new MerchantLookup(organisations), organisations, countries, profiles, audit, merchantSyncService, Clock.systemUTC()); }

    @Test
    void rejectsReadOnlyStageAsUnknownFieldBeforeWrite() {
        var body = mapper.createObjectNode().put("stage", "LIVE");
        assertThatThrownBy(() -> service.update(12, body, actor))
                .isInstanceOf(ValidationException.class)
                .satisfies(e -> assertThat(((ValidationException) e).getErrorCode()).isEqualTo(ErrorCode.UNKNOWN_FIELD));
        verifyNoInteractions(organisations, audit, merchantSyncService);
    }

    @Test
    void tradingNameChangeSendsAnApprovedMerchantToPaymentServices() {
        Organisation merchant = merchant(OrganisationStatus.ACTIVE);
        when(organisations.findByIdAndDeletedFalse(12L)).thenReturn(Optional.of(merchant));

        service.update(12, mapper.createObjectNode().put("tradingName", "Acme Two"), actor);

        verify(merchantSyncService).sendAfterCommit(merchant);
    }

    @Test
    void websiteOnlyChangeIsNotSent() {
        when(organisations.findByIdAndDeletedFalse(12L)).thenReturn(Optional.of(merchant(OrganisationStatus.ACTIVE)));

        service.update(12, mapper.createObjectNode().put("website", "https://acme.example"), actor);

        verifyNoInteractions(merchantSyncService);
    }

    @Test
    void tradingNameChangeOnAPendingMerchantIsNotSentUntilKybIsApproved() {
        when(organisations.findByIdAndDeletedFalse(12L)).thenReturn(Optional.of(merchant(OrganisationStatus.PENDING)));

        service.update(12, mapper.createObjectNode().put("tradingName", "Acme Two"), actor);

        verifyNoInteractions(merchantSyncService);
    }

    private static Organisation merchant(OrganisationStatus status) {
        Country kenya = new Country();
        ReflectionTestUtils.setField(kenya, "id", 1L);
        Organisation merchant = new Organisation();
        merchant.setId(12L);
        merchant.setTradingName("Acme");
        merchant.setRegistrationNumber("PVT-1");
        merchant.setCountry(kenya);
        merchant.setStatus(status);
        return merchant;
    }

}

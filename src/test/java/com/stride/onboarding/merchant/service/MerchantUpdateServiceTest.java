package com.stride.onboarding.merchant.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.onboarding.merchant.model.Organisation;
import com.stride.onboarding.merchant.repository.CountryRepository;
import com.stride.onboarding.merchant.repository.OrganisationRepository;
import com.stride.onboarding.shared.audit.AuditWriter;
import com.stride.onboarding.shared.exception.ErrorCode;
import com.stride.onboarding.shared.exception.ValidationException;
import com.stride.onboarding.shared.dto.AccessSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MerchantUpdateServiceTest {
    @Mock OrganisationRepository organisations;
    @Mock CountryRepository countries;
    @Mock MerchantProfileService profiles;
    @Mock AuditWriter audit;
    MerchantUpdateService service;
    ObjectMapper mapper = new ObjectMapper();
    AccessSession actor = new AccessSession(AccessSession.PrincipalType.USER, 7, "family");

    @BeforeEach
    void setUp() { service = new MerchantUpdateService(new MerchantLookup(organisations), organisations, countries, profiles, audit, Clock.systemUTC()); }

    @Test
    void rejectsReadOnlyStageAsUnknownFieldBeforeWrite() {
        var body = mapper.createObjectNode().put("stage", "LIVE");
        assertThatThrownBy(() -> service.update(12, body, actor))
                .isInstanceOf(ValidationException.class)
                .satisfies(e -> assertThat(((ValidationException) e).getErrorCode()).isEqualTo(ErrorCode.UNKNOWN_FIELD));
        verifyNoInteractions(organisations, audit);
    }

}

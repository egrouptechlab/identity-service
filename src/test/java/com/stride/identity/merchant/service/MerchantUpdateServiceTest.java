package com.stride.identity.merchant.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.reference.CountryRepository;
import com.stride.identity.platform.organisation.OrganisationRepository;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.shared.exception.ErrorCode;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.platform.security.AccessSession;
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

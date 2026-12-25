package com.stride.identity.merchant.service;

import com.stride.identity.merchant.dto.KybCheckRequest;
import com.stride.identity.merchant.mapper.KybCheckMapper;
import com.stride.identity.merchant.model.KybSubjectType;
import com.stride.identity.merchant.provider.CheckProvider;
import com.stride.identity.merchant.repository.KycCheckRepository;
import com.stride.identity.merchant.repository.KycDocumentRepository;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.platform.security.PrincipalType;
import com.stride.identity.shared.exception.ValidationException;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class MerchantCheckServiceTest {
    @Mock
    MerchantLookup merchantLookup;
    @Mock
    MerchantDocumentOwnership ownership;
    @Mock
    KycDocumentRepository documents;
    @Mock
    KycCheckRepository checks;
    @Mock
    CheckProvider checkProvider;
    @Mock
    MerchantProfileService profiles;
    @Mock
    KybCheckMapper checkMapper;
    @Mock
    AuditWriter audit;
    @Mock
    Clock clock;
    @InjectMocks
    MerchantCheckService service;

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "UNKNOWN"})
    void manualCheckWithoutASupportedResultIsRefused(String result) {
        KybCheckRequest request = KybCheckRequest.builder().subjectType(KybSubjectType.ORGANISATION).subjectId(12L)
                .mode("MANUAL").result(result).note("Checked by hand").build();

        assertThatThrownBy(() -> service.record(12, request, new AccessSession(PrincipalType.USER, 7, "family")))
                .isInstanceOf(ValidationException.class)
                .satisfies(e -> assertThat(((ValidationException) e).getErrors()).extracting("field").containsExactly("result"));
        verifyNoInteractions(checks, audit);
    }
}

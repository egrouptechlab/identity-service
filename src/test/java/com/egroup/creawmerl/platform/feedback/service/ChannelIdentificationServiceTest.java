package com.egroup.creawmerl.platform.feedback.service;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.egroup.creawmerl.platform.feedback.dto.IdentifyCallerRequestDto;
import com.egroup.creawmerl.platform.feedback.dto.IdentifyResultDto;
import com.egroup.creawmerl.platform.feedback.model.FeedbackChannel;
import com.egroup.creawmerl.platform.feedback.model.IdentifiedBy;
import com.egroup.creawmerl.platform.feedback.model.IdentifyResult;
import com.egroup.creawmerl.platform.participants.dto.CallerMatch;
import com.egroup.creawmerl.platform.participants.dto.CallerMatchDto;
import com.egroup.creawmerl.platform.participants.service.participant.CallerIdentificationService;
import com.egroup.creawmerl.shared.redis.RedisUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.slf4j.LoggerFactory;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ChannelIdentificationService: the identify answer the channels service gets")
class ChannelIdentificationServiceTest {

    private static final String PHONE = "+254712345678";
    private static final String ID_NUMBER = "12345678";

    @Mock
    private CallerIdentificationService callerIdentification;
    @Mock
    private RedisUtil redis;

    private ChannelIdentificationService service;

    @BeforeEach
    void setUp() {
        service = new ChannelIdentificationService(callerIdentification, new CallerTokenService(redis, ChannelTestData.PROPERTIES),
                ChannelTestData.PROPERTIES);
    }

    private static IdentifyCallerRequestDto byPhone() {
        return new IdentifyCallerRequestDto(FeedbackChannel.USSD, PHONE, null);
    }

    private static IdentifyCallerRequestDto byId() {
        return new IdentifyCallerRequestDto(FeedbackChannel.USSD, PHONE, ID_NUMBER);
    }

    @Test
    @DisplayName("one participant on the phone is IDENTIFIED by PHONE, with a caller token that never holds the ID number")
    void phone() {
        when(callerIdentification.byPhone(PHONE, 18)).thenReturn(new CallerMatchDto(CallerMatch.ONE, 7, true));

        IdentifyResultDto result = service.identify(byPhone());

        assertThat(result.result()).isEqualTo(IdentifyResult.IDENTIFIED);
        assertThat(result.identifiedBy()).isEqualTo(IdentifiedBy.PHONE);
        assertThat(result.callerToken()).startsWith("ct_");
        ArgumentCaptor<String> stored = ArgumentCaptor.forClass(String.class);
        verify(redis).set(anyString(), stored.capture(), any(Duration.class));
        assertThat(stored.getValue()).contains("\"participantId\":7");
    }

    @Test
    @DisplayName("a shared phone is SEVERAL and an unknown one NOT_FOUND, with no token and no names")
    void phoneNotEnough() {
        when(callerIdentification.byPhone(PHONE, 18)).thenReturn(new CallerMatchDto(CallerMatch.SEVERAL, null, false));
        assertThat(service.identify(byPhone())).isEqualTo(new IdentifyResultDto(IdentifyResult.SEVERAL, null, null));

        when(callerIdentification.byPhone(PHONE, 18)).thenReturn(CallerMatchDto.NONE);
        assertThat(service.identify(byPhone())).isEqualTo(new IdentifyResultDto(IdentifyResult.NOT_FOUND, null, null));
        verify(redis, never()).set(anyString(), anyString(), any());
    }

    @Test
    @DisplayName("an ID number matching one participant is IDENTIFIED by ID_NUMBER, or by PHONE when it is their own phone")
    void idNumber() {
        when(callerIdentification.byIdNumber(ID_NUMBER, PHONE, 18)).thenReturn(new CallerMatchDto(CallerMatch.ONE, 7, false));
        assertThat(service.identify(byId()).identifiedBy()).isEqualTo(IdentifiedBy.ID_NUMBER);

        when(callerIdentification.byIdNumber(ID_NUMBER, PHONE, 18)).thenReturn(new CallerMatchDto(CallerMatch.ONE, 7, true));
        assertThat(service.identify(byId()).identifiedBy()).isEqualTo(IdentifiedBy.PHONE);
    }

    @Test
    @DisplayName("the ID number never reaches the caller token's Redis value, the answer or a log line")
    void idNumberDropped() {
        when(callerIdentification.byIdNumber(ID_NUMBER, PHONE, 18)).thenReturn(new CallerMatchDto(CallerMatch.ONE, 7, false));
        Logger logger = (Logger) LoggerFactory.getLogger(ChannelIdentificationService.class);
        ListAppender<ILoggingEvent> logs = new ListAppender<>();
        logs.start();
        logger.addAppender(logs);
        try {
            IdentifyResultDto result = service.identify(byId());

            ArgumentCaptor<String> stored = ArgumentCaptor.forClass(String.class);
            verify(redis).set(anyString(), stored.capture(), any(Duration.class));
            assertThat(stored.getValue()).doesNotContain(ID_NUMBER);
            assertThat(result.toString()).doesNotContain(ID_NUMBER);
            assertThat(logs.list).isNotEmpty().allSatisfy(event -> assertThat(event.getFormattedMessage()).doesNotContain(ID_NUMBER));
        } finally {
            logger.detachAppender(logs);
        }
    }

    @Test
    @DisplayName("an ID number that doesn't match exactly one eligible participant is NOT_CONFIRMED, never which reason")
    void idNotConfirmed() {
        when(callerIdentification.byIdNumber(ID_NUMBER, PHONE, 18)).thenReturn(CallerMatchDto.NONE);

        assertThat(service.identify(byId())).isEqualTo(new IdentifyResultDto(IdentifyResult.NOT_CONFIRMED, null, null));
        verify(callerIdentification, never()).byPhone(anyString(), org.mockito.ArgumentMatchers.anyInt());
    }
}

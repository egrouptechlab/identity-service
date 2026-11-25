package com.egroup.creawmerl.platform.feedback.service;

import com.egroup.creawmerl.platform.feedback.dto.CallerSession;
import com.egroup.creawmerl.platform.feedback.dto.ChannelRef;
import com.egroup.creawmerl.platform.feedback.model.FeedbackSubject;
import com.egroup.creawmerl.platform.feedback.model.IdentifiedBy;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.redis.RedisKeys;
import com.egroup.creawmerl.shared.redis.RedisUtil;
import com.egroup.creawmerl.shared.util.Hashing;
import com.egroup.creawmerl.shared.util.JsonUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("CallerTokenService: who a channel caller is, without the channels service ever holding their id")
class CallerTokenServiceTest {

    private static final String TOKEN = "ct_9f2abc";
    private static final String KEY = RedisKeys.channelCaller(Hashing.hashSha256(TOKEN));
    private static final ChannelRef SESSION = ChannelRef.subject(FeedbackSubject.COUNSELLING_SESSION, 301, 1, 41, null);

    @Mock
    private RedisUtil redis;

    private CallerTokenService service;

    @BeforeEach
    void setUp() {
        service = new CallerTokenService(redis, ChannelTestData.PROPERTIES);
    }

    @Test
    @DisplayName("a token is random, stored only by its hash for 24 hours, and holds the participant and how they were identified")
    void issue() {
        String token = service.issue(7, IdentifiedBy.PHONE);

        assertThat(token).startsWith("ct_").hasSizeGreaterThan(40).isNotEqualTo(service.issue(7, IdentifiedBy.PHONE));
        ArgumentCaptor<String> value = ArgumentCaptor.forClass(String.class);
        verify(redis).set(eq(RedisKeys.channelCaller(Hashing.hashSha256(token))), value.capture(), eq(Duration.ofHours(24)));
        assertThat(JsonUtils.fromJson(value.getValue(), CallerSession.class)).contains(new CallerSession(7, IdentifiedBy.PHONE, Map.of()));
        assertThat(value.getValue()).doesNotContain(token);
    }

    @Test
    @DisplayName("an unknown or expired token is 404")
    void unknown() {
        assertThatThrownBy(() -> service.require("ct_gone")).isInstanceOfSatisfying(NotFoundException.class,
                e -> assertThat(e.getMessage()).isEqualTo("This caller isn't known. Identify them again."));
    }

    @Test
    @DisplayName("refs are unguessable without the token, the same each time for the same item, and different for another caller")
    void refs() {
        String ref = service.refFor(TOKEN, SESSION);

        assertThat(ref).startsWith("r").isEqualTo(service.refFor(TOKEN, SESSION))
                .isNotEqualTo(service.refFor("ct_other", SESSION))
                .isNotEqualTo(service.refFor(TOKEN, ChannelRef.subject(FeedbackSubject.COUNSELLING_SESSION, 302, 1, 41, null)))
                .doesNotContain("301", "COUNSELLING");
    }

    @Test
    @DisplayName("new refs are added to the caller's map without moving its expiry")
    void addRefs() {
        ChannelRef group = ChannelRef.group(31, 3);
        when(redis.get(KEY)).thenReturn(JsonUtils.toJson(new CallerSession(7, IdentifiedBy.PHONE, Map.of("rOld", group))));
        when(redis.ttl(KEY)).thenReturn(Duration.ofHours(20));

        service.addRefs(TOKEN, Map.of("rNew", SESSION));

        ArgumentCaptor<String> value = ArgumentCaptor.forClass(String.class);
        verify(redis).setIfPresent(eq(KEY), value.capture(), eq(Duration.ofHours(20)));
        assertThat(JsonUtils.fromJson(value.getValue(), CallerSession.class).orElseThrow().refs())
                .isEqualTo(Map.of("rOld", group, "rNew", SESSION));
    }
}

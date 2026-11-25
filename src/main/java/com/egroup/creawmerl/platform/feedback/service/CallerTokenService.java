package com.egroup.creawmerl.platform.feedback.service;

import com.egroup.creawmerl.platform.feedback.config.FeedbackChannelProperties;
import com.egroup.creawmerl.platform.feedback.dto.CallerSession;
import com.egroup.creawmerl.platform.feedback.dto.ChannelRef;
import com.egroup.creawmerl.platform.feedback.model.IdentifiedBy;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.redis.RedisKeys;
import com.egroup.creawmerl.shared.redis.RedisUtil;
import com.egroup.creawmerl.shared.util.Hashing;
import com.egroup.creawmerl.shared.util.JsonUtils;
import com.egroup.creawmerl.shared.util.SecureTokenGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Caller tokens: the channels service holds a token, never a participant id, and the backend works out who the
 * caller is from it. A token is random, stored only by its hash with the participant, how they were identified
 * and the refs their context handed out, and lasts {@code callerTokenTtl} (long enough for the retry queue).
 *
 * <p>A ref is derived from the token and the item, so it can't be guessed without the token, stays the same when
 * the context is fetched again, and says nothing about what it points at.</p>
 */
@Service
@RequiredArgsConstructor
public class CallerTokenService {

    static final String UNKNOWN_CALLER = "This caller isn't known. Identify them again.";
    private static final String TOKEN_PREFIX = "ct_";
    private static final int REF_LENGTH = 12;

    private final RedisUtil redis;
    private final FeedbackChannelProperties properties;

    /** A new token for an identified participant. */
    public String issue(final int participantId, final IdentifiedBy identifiedBy) {
        String token = TOKEN_PREFIX + SecureTokenGenerator.generate();
        redis.set(key(token), JsonUtils.toJson(new CallerSession(participantId, identifiedBy, Map.of())), properties.callerTokenTtl());
        return token;
    }

    /** The caller a live token stands for. */
    public Optional<CallerSession> find(final String token) {
        return JsonUtils.fromJson(redis.get(key(token)), CallerSession.class);
    }

    /** @throws NotFoundException 404 for an unknown or expired token, or an anonymous caller, who has none */
    public CallerSession require(final String token) {
        return find(token).orElseThrow(() -> new NotFoundException(UNKNOWN_CALLER));
    }

    /** The opaque ref the caller with {@code token} sees for {@code ref}. */
    public String refFor(final String token, final ChannelRef ref) {
        String item = ref.kind() + ":" + ref.subjectType() + ":" + ref.id();
        return "r" + Hashing.hashSha256(token + "|" + item).substring(0, REF_LENGTH);
    }

    /** Adds {@code refs} to the caller's map, keeping the token's expiry; nothing happens once the token has expired. */
    public void addRefs(final String token, final Map<String, ChannelRef> refs) {
        find(token).ifPresent(session -> {
            Duration remaining = redis.ttl(key(token));
            if (remaining.isZero()) return;
            Map<String, ChannelRef> merged = new HashMap<>(session.refs());
            merged.putAll(refs);
            redis.setIfPresent(key(token), JsonUtils.toJson(new CallerSession(session.participantId(), session.identifiedBy(), merged)),
                    remaining);
        });
    }

    private static String key(final String token) {
        return RedisKeys.channelCaller(Hashing.hashSha256(token));
    }
}

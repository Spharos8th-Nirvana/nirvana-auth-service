package com.nirvana.auth.repository;

import java.time.Duration;
import java.util.UUID;
import java.util.function.Supplier;

import com.nirvana.auth.domain.SocialIdentity;
import com.nirvana.auth.domain.SocialProvider;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

@Repository
@RequiredArgsConstructor
public class SocialOAuthRedisRepository {

    private static final Duration STATE_TTL = Duration.ofMinutes(5);
    private static final Duration SIGNUP_TTL = Duration.ofMinutes(10);
    private final StringRedisTemplate redis;
    private final ObjectMapper json;

    public void saveState(SocialProvider provider, UUID state, String browserChallenge) {
        set(stateKey(provider, state, browserChallenge), "1", STATE_TTL);
    }

    public boolean consumeState(SocialProvider provider, UUID state, String browserChallenge) {
        return getAndDelete(stateKey(provider, state, browserChallenge)) != null;
    }

    public UUID saveSignup(SocialProvider provider, SocialIdentity identity) {
        UUID token = UUID.randomUUID();
        set(signupKey(token), json.writeValueAsString(new SignupProof(provider, identity)),
                SIGNUP_TTL);
        return token;
    }

    public SignupProof getSignup(UUID token) {
        String value = execute(() -> redis.opsForValue().get(signupKey(token)));
        if (value == null) {
            throw new BusinessException(ErrorCode.INVALID_SOCIAL_SIGNUP_TOKEN);
        }
        return json.readValue(value, SignupProof.class);
    }

    public void consumeSignup(UUID token) {
        if (getAndDelete(signupKey(token)) == null) {
            throw new BusinessException(ErrorCode.INVALID_SOCIAL_SIGNUP_TOKEN);
        }
    }

    private void set(String key, String value, Duration ttl) {
        execute(() -> {
            redis.opsForValue().set(key, value, ttl);
            return null;
        });
    }

    private String getAndDelete(String key) {
        return execute(() -> redis.opsForValue().getAndDelete(key));
    }

    private static <T> T execute(Supplier<T> operation) {
        try {
            return operation.get();
        } catch (DataAccessException exception) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, exception);
        }
    }

    private static String stateKey(SocialProvider provider, UUID state, String browserChallenge) {
        return "auth:social:state:" + provider + ":" + state + ":" + browserChallenge;
    }

    private static String signupKey(UUID token) {
        return "auth:social:signup:" + token;
    }

    public record SignupProof(SocialProvider provider, SocialIdentity identity) {}
}

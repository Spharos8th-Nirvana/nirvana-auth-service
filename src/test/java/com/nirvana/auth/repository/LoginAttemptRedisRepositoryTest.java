package com.nirvana.auth.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.nirvana.auth.domain.AccountType;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

@EnabledIfEnvironmentVariable(named = "AUTH_TEST_REDIS_PORT", matches = "[0-9]+")
class LoginAttemptRedisRepositoryTest {

    private final String email = UUID.randomUUID() + "@example.invalid";
    private LettuceConnectionFactory connection;
    private StringRedisTemplate redis;
    private LoginAttemptRedisRepository attempts;

    @BeforeEach
    void connect() {
        connection = new LettuceConnectionFactory("127.0.0.1", Integer.parseInt(System.getenv("AUTH_TEST_REDIS_PORT")));
        connection.afterPropertiesSet();
        redis = new StringRedisTemplate(connection);
        attempts = new LoginAttemptRedisRepository(redis);
    }

    @AfterEach
    void disconnect() {
        try {
            for (AccountType type : AccountType.values()) {
                redis.delete(List.of(LoginAttemptRedisRepository.failureKey(type, email),
                        LoginAttemptRedisRepository.lockKey(type, email)));
            }
        } finally {
            connection.destroy();
        }
    }

    @Test
    void locksForFiveMinutesOnFifthConsecutiveFailure() {
        for (int i = 0; i < 4; i++) {
            attempts.recordFailure(AccountType.USER, email);
        }
        assertThat(attempts.isLocked(AccountType.USER, email)).isFalse();
        assertThat(redis.getExpire(LoginAttemptRedisRepository.failureKey(AccountType.USER, email), TimeUnit.SECONDS))
                .isBetween(295L, 300L);

        attempts.recordFailure(AccountType.USER, email);

        assertThat(attempts.isLocked(AccountType.USER, email)).isTrue();
        assertThat(redis.getExpire(LoginAttemptRedisRepository.lockKey(AccountType.USER, email), TimeUnit.SECONDS))
                .isBetween(295L, 300L);
    }

    @Test
    void unlockRemovesLockAndFailureCount() {
        for (int i = 0; i < 5; i++) {
            attempts.recordFailure(AccountType.USER, email);
        }
        attempts.recordFailure(AccountType.OPERATOR, email);

        attempts.unlock(AccountType.USER, email);

        assertThat(attempts.isLocked(AccountType.USER, email)).isFalse();
        assertThat(redis.hasKey(LoginAttemptRedisRepository.failureKey(AccountType.USER, email))).isFalse();
        assertThat(redis.hasKey(LoginAttemptRedisRepository.failureKey(AccountType.OPERATOR, email))).isTrue();
    }

    @Test
    void successClearsFailureCount() {
        for (int i = 0; i < 4; i++) {
            attempts.recordFailure(AccountType.USER, email);
        }
        attempts.clearFailures(AccountType.USER, email);
        attempts.recordFailure(AccountType.USER, email);

        assertThat(attempts.isLocked(AccountType.USER, email)).isFalse();
    }

    @Test
    void countsEachLoginTypeSeparatelyAndIgnoresEmailCase() {
        for (int i = 0; i < 5; i++) {
            attempts.recordFailure(AccountType.USER, email.toUpperCase());
        }

        assertThat(attempts.isLocked(AccountType.USER, " " + email + " ")).isTrue();
        assertThat(attempts.isLocked(AccountType.OPERATOR, email)).isFalse();
        assertThat(attempts.isLocked(AccountType.ADMIN, email)).isFalse();
    }
}

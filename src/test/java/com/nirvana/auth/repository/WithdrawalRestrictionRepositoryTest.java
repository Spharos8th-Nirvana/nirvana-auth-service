package com.nirvana.auth.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

@EnabledIfEnvironmentVariable(named = "AUTH_TEST_REDIS_PORT", matches = "[0-9]+")
class WithdrawalRestrictionRepositoryTest {
    @Test
    void writesGatewayKeyUntilExplicitlyCleared() {
        int port = Integer.parseInt(System.getenv("AUTH_TEST_REDIS_PORT"));
        var connection = new LettuceConnectionFactory("127.0.0.1", port);
        connection.afterPropertiesSet();
        var redis = new StringRedisTemplate(connection);
        var restrictions = new WithdrawalRestrictionRepository(redis);
        String uuid = UUID.randomUUID().toString();
        String key = "auth:withdrawal-pending:" + uuid;
        try {
            restrictions.restrict(uuid);

            assertThat(redis.opsForValue().get(key)).isEqualTo("1");
            assertThat(redis.getExpire(key)).isEqualTo(-1L);
            assertThat(restrictions.clear(uuid)).isTrue();
            assertThat(redis.hasKey(key)).isFalse();
        } finally {
            try {
                redis.delete(key);
            } finally {
                connection.destroy();
            }
        }
    }
}

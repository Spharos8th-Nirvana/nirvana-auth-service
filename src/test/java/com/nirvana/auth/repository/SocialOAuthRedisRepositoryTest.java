package com.nirvana.auth.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import com.nirvana.auth.domain.SocialIdentity;
import com.nirvana.auth.domain.SocialProvider;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import tools.jackson.databind.json.JsonMapper;

@EnabledIfEnvironmentVariable(named = "AUTH_TEST_REDIS_PORT", matches = "[0-9]+")
class SocialOAuthRedisRepositoryTest {

    private LettuceConnectionFactory connection;
    private SocialOAuthRedisRepository proofs;

    @BeforeEach
    void connect() {
        connection = new LettuceConnectionFactory("127.0.0.1", Integer.parseInt(System.getenv("AUTH_TEST_REDIS_PORT")));
        connection.afterPropertiesSet();
        proofs = new SocialOAuthRedisRepository(new StringRedisTemplate(connection), JsonMapper.builder().build());
    }

    @AfterEach
    void disconnect() {
        connection.destroy();
    }

    @Test
    void stateCanBeConsumedOnceAndOnlyByTheMatchingProviderAndBrowser() {
        UUID state = UUID.randomUUID();
        String challenge = "ab".repeat(32);
        proofs.saveState(SocialProvider.KAKAO, state, challenge);

        assertThat(proofs.consumeState(SocialProvider.NAVER, state, challenge)).isFalse();
        assertThat(proofs.consumeState(SocialProvider.KAKAO, state, "12".repeat(32))).isFalse();
        assertThat(proofs.consumeState(SocialProvider.KAKAO, state, challenge)).isTrue();
        assertThat(proofs.consumeState(SocialProvider.KAKAO, state, challenge)).isFalse();
    }

    @Test
    void signupProofRoundTripsAndCanBeConsumedOnlyOnce() {
        var identity = new SocialIdentity("member", "member@example.com", true);
        UUID token = proofs.saveSignup(SocialProvider.GOOGLE, identity);

        assertThat(proofs.getSignup(token))
                .isEqualTo(new SocialOAuthRedisRepository.SignupProof(SocialProvider.GOOGLE, identity));
        proofs.consumeSignup(token);
        assertThatThrownBy(() -> proofs.consumeSignup(token))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.INVALID_SOCIAL_SIGNUP_TOKEN));
    }
}

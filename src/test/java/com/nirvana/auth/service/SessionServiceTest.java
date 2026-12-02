package com.nirvana.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jwt.SignedJWT;
import com.nirvana.auth.config.JwtProperties;
import com.nirvana.auth.config.SessionProperties;
import com.nirvana.auth.domain.AccountType;
import com.nirvana.auth.dto.token.TokenPair;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.SessionRedisRepository;
import com.nirvana.auth.service.token.AccessTokenProvider;
import com.nirvana.auth.service.token.RefreshTokenGenerator;
import com.nirvana.auth.support.TestJwtKeys;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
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
class SessionServiceTest {

    private static final String ACCOUNT_UUID = "74497355-d7cb-494f-8220-e9eb186c1e8c";
    private static final String OTHER_ACCOUNT = "0b8f6a3e-6c2d-4f1e-9a57-3d2c1b0a9f8e";
    private static final Duration ACCESS_TTL = Duration.ofMinutes(15);

    private final MutableClock clock = new MutableClock(Instant.now());
    private final RefreshTokenGenerator generator = new RefreshTokenGenerator();
    private final List<String> sids = new ArrayList<>();
    private LettuceConnectionFactory connection;
    private StringRedisTemplate redis;
    private SessionService sessions;

    @BeforeEach
    void connect() {
        connection = new LettuceConnectionFactory("127.0.0.1", Integer.parseInt(System.getenv("AUTH_TEST_REDIS_PORT")));
        connection.afterPropertiesSet();
        redis = new StringRedisTemplate(connection);
        var jwt = new JwtProperties("auth-service", TestJwtKeys.KEY_ID, TestJwtKeys.privateKeyPem(), ACCESS_TTL);
        sessions = new SessionService(new SessionRedisRepository(redis), new AccessTokenProvider(jwt, clock),
                generator, new SessionProperties(Duration.ofDays(14), Duration.ofDays(30)), clock);
    }

    @AfterEach
    void disconnect() {
        try {
            for (String sid : sids) {
                redis.delete(List.of("auth:session:" + sid, "auth:revoked-sid:" + sid));
            }
            redis.delete(List.of("auth:account-sessions:" + ACCOUNT_UUID, "auth:account-sessions:" + OTHER_ACCOUNT));
        } finally {
            connection.destroy();
        }
    }

    @Test
    void startsSessionWithFourteenDayRefreshAndSidInAccessToken() throws Exception {
        TokenPair pair = start();
        String sid = sidOf(pair);

        assertThat(SignedJWT.parse(pair.accessToken()).getJWTClaimsSet().getStringClaim("sid")).isEqualTo(sid);
        assertThat(pair.expiresIn()).isEqualTo(ACCESS_TTL.toSeconds());
        assertThat(redis.getExpire("auth:session:" + sid, TimeUnit.DAYS)).isEqualTo(13L);
        assertThat(redis.opsForHash().get("auth:session:" + sid, "accountType")).isEqualTo("USER");
        assertThat(redis.hasKey("auth:refresh:" + pair.refreshToken())).isFalse();
    }

    @Test
    void rotatesRefreshTokenAndKeepsSid() throws Exception {
        TokenPair first = start();
        clock.advance(Duration.ofMinutes(20));

        TokenPair second = sessions.refresh(first.refreshToken());

        assertThat(second.refreshToken()).isNotEqualTo(first.refreshToken());
        assertThat(sidOf(second)).isEqualTo(sidOf(first));
        assertThat(SignedJWT.parse(second.accessToken()).getJWTClaimsSet().getSubject()).isEqualTo(ACCOUNT_UUID);
        assertThat(sessions.refresh(second.refreshToken()).refreshToken()).isNotEqualTo(second.refreshToken());
    }

    @Test
    void reusingRotatedRefreshTokenRevokesTheWholeSession() {
        TokenPair first = start();
        String sid = sidOf(first);
        TokenPair second = sessions.refresh(first.refreshToken());

        expectUnauthorized(() -> sessions.refresh(first.refreshToken()));

        assertThat(redis.hasKey("auth:session:" + sid)).isFalse();
        assertThat(redis.getExpire("auth:revoked-sid:" + sid, TimeUnit.SECONDS)).isBetween(1L, ACCESS_TTL.toSeconds());
        expectUnauthorized(() -> sessions.refresh(second.refreshToken()));
    }

    @Test
    void refreshNeverExtendsBeyondThirtyDaysFromLogin() {
        TokenPair pair = start();
        String sid = sidOf(pair);

        clock.advance(Duration.ofDays(13));
        pair = sessions.refresh(pair.refreshToken());
        clock.advance(Duration.ofDays(13));
        pair = sessions.refresh(pair.refreshToken());
        assertThat(redis.getExpire("auth:session:" + sid, TimeUnit.HOURS)).isBetween(95L, 96L);

        clock.advance(Duration.ofDays(4));
        String last = pair.refreshToken();
        expectUnauthorized(() -> sessions.refresh(last));
    }

    @Test
    void rejectsUnknownOrMalformedRefreshTokens() {
        TokenPair pair = start();

        expectUnauthorized(() -> sessions.refresh("garbage"));
        expectUnauthorized(() -> sessions.refresh(generator.generate(sidOf(pair))));
        expectUnauthorized(() -> sessions.refresh(generator.generate(UUID.randomUUID().toString())));
        assertThat(sessions.refresh(pair.refreshToken())).isNotNull();
    }

    @Test
    void logoutRevokesOnlyThatSessionForRemainingAccessLifetimeAndIsIdempotent() {
        TokenPair browserA = start();
        TokenPair browserB = start();
        clock.advance(Duration.ofMinutes(5));

        sessions.logout(browserA.refreshToken());
        sessions.logout(browserA.refreshToken());
        sessions.logout("garbage");
        sessions.logout(null);

        String sid = sidOf(browserA);
        assertThat(redis.hasKey("auth:session:" + sid)).isFalse();
        assertThat(redis.getExpire("auth:revoked-sid:" + sid, TimeUnit.SECONDS)).isBetween(1L, 600L);
        expectUnauthorized(() -> sessions.refresh(browserA.refreshToken()));
        assertThat(sessions.refresh(browserB.refreshToken())).isNotNull();
    }

    @Test
    void indexesSessionsByAccountForMaxLifetime() {
        TokenPair browserA = start();
        TokenPair browserB = start();

        assertThat(redis.opsForSet().members("auth:account-sessions:" + ACCOUNT_UUID))
                .containsExactlyInAnyOrder(sidOf(browserA), sidOf(browserB));
        assertThat(redis.getExpire("auth:account-sessions:" + ACCOUNT_UUID, TimeUnit.DAYS)).isEqualTo(29L);
    }

    @Test
    void revokesOtherSessionsAndKeepsTheRequestingOne() {
        TokenPair current = start();
        TokenPair otherBrowser = start();
        TokenPair rotatedAway = start();
        TokenPair rotated = sessions.refresh(rotatedAway.refreshToken());
        TokenPair otherAccount = start(OTHER_ACCOUNT);
        clock.advance(Duration.ofMinutes(5));

        assertThat(sessions.revokeOtherSessions(ACCOUNT_UUID, sidOf(current))).isEqualTo(2);

        for (TokenPair revoked : List.of(otherBrowser, rotated)) {
            String sid = sidOf(revoked);
            assertThat(redis.hasKey("auth:session:" + sid)).isFalse();
            assertThat(redis.getExpire("auth:revoked-sid:" + sid, TimeUnit.SECONDS)).isBetween(1L, 600L);
            expectUnauthorized(() -> sessions.refresh(revoked.refreshToken()));
        }
        expectUnauthorized(() -> sessions.refresh(rotatedAway.refreshToken()));
        assertThat(redis.opsForSet().members("auth:account-sessions:" + ACCOUNT_UUID))
                .containsExactly(sidOf(current));
        assertThat(redis.hasKey("auth:revoked-sid:" + sidOf(current))).isFalse();
        assertThat(sessions.refresh(current.refreshToken())).isNotNull();
        assertThat(sessions.refresh(otherAccount.refreshToken())).isNotNull();
    }

    @Test
    void revokingOthersWithOnlyTheCurrentSessionRevokesNothing() {
        TokenPair current = start();

        assertThat(sessions.revokeOtherSessions(ACCOUNT_UUID, sidOf(current))).isZero();
        assertThat(sessions.refresh(current.refreshToken())).isNotNull();
    }

    @Test
    void rejectsMissingEndedOrForeignKeepSid() {
        TokenPair current = start();
        TokenPair foreign = start(OTHER_ACCOUNT);

        expectUnauthorized(() -> sessions.revokeOtherSessions(ACCOUNT_UUID, null));
        expectUnauthorized(() -> sessions.revokeOtherSessions(ACCOUNT_UUID, " "));
        expectUnauthorized(() -> sessions.revokeOtherSessions(ACCOUNT_UUID, UUID.randomUUID().toString()));
        expectUnauthorized(() -> sessions.revokeOtherSessions(ACCOUNT_UUID, sidOf(foreign)));
        assertThat(sessions.refresh(current.refreshToken())).isNotNull();

        sessions.logout(current.refreshToken());
        expectUnauthorized(() -> sessions.revokeOtherSessions(ACCOUNT_UUID, sidOf(current)));
    }

    @Test
    void revokesAllSessionsOfTheAccount() {
        TokenPair first = start();
        TokenPair second = start();
        TokenPair otherAccount = start(OTHER_ACCOUNT);
        clock.advance(Duration.ofMinutes(5));

        assertThat(sessions.revokeAllSessions(ACCOUNT_UUID)).isEqualTo(2);

        for (TokenPair revoked : List.of(first, second)) {
            String sid = sidOf(revoked);
            assertThat(redis.hasKey("auth:session:" + sid)).isFalse();
            assertThat(redis.getExpire("auth:revoked-sid:" + sid, TimeUnit.SECONDS)).isBetween(1L, 600L);
            expectUnauthorized(() -> sessions.refresh(revoked.refreshToken()));
        }
        assertThat(redis.hasKey("auth:account-sessions:" + ACCOUNT_UUID)).isFalse();
        assertThat(sessions.refresh(otherAccount.refreshToken())).isNotNull();
    }

    @Test
    void revokingAllWithoutSessionsRevokesNothing() {
        assertThat(sessions.revokeAllSessions(ACCOUNT_UUID)).isZero();
    }

    private TokenPair start() {
        return start(ACCOUNT_UUID);
    }

    private TokenPair start(String accountUuid) {
        TokenPair pair = sessions.start(accountUuid, AccountType.USER);
        sids.add(sidOf(pair));
        return pair;
    }

    private String sidOf(TokenPair pair) {
        return generator.sidOf(pair.refreshToken()).orElseThrow();
    }

    private static void expectUnauthorized(Runnable action) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessException.class,
                exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));
    }

    /** Redis TTL은 실제 시간으로 흐르므로, 시계를 앞당긴 만큼 TTL 계산만 달라진다. */
    private static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}

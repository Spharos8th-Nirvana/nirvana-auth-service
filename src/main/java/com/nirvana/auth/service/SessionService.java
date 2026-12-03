package com.nirvana.auth.service;

import com.nirvana.auth.config.SessionProperties;
import com.nirvana.auth.domain.AccountType;
import com.nirvana.auth.dto.token.IssuedAccessToken;
import com.nirvana.auth.dto.token.TokenPair;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.SessionRedisRepository;
import com.nirvana.auth.repository.SessionRedisRepository.SessionOwner;
import com.nirvana.auth.service.token.AccessTokenProvider;
import com.nirvana.auth.service.token.RefreshTokenGenerator;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 브라우저 로그인 세션(sid) 단위로 토큰을 발급·회전·폐기한다 (AUTH-32·37·38·43).
 */
@Slf4j
@Service
public class SessionService {

    private final SessionRedisRepository sessions;
    private final AccessTokenProvider accessTokens;
    private final RefreshTokenGenerator refreshTokens;
    private final SessionProperties properties;
    private final Clock clock;

    @Autowired
    public SessionService(SessionRedisRepository sessions, AccessTokenProvider accessTokens,
                          RefreshTokenGenerator refreshTokens, SessionProperties properties) {
        this(sessions, accessTokens, refreshTokens, properties, Clock.systemUTC());
    }

    SessionService(SessionRedisRepository sessions, AccessTokenProvider accessTokens,
                   RefreshTokenGenerator refreshTokens, SessionProperties properties, Clock clock) {
        this.sessions = sessions;
        this.accessTokens = accessTokens;
        this.refreshTokens = refreshTokens;
        this.properties = properties;
        this.clock = clock;
    }

    /** 로그인 성공 후 새 세션을 만든다. */
    public TokenPair start(String accountUuid, AccountType accountType) {
        String sid = UUID.randomUUID().toString();
        Instant now = clock.instant();
        IssuedAccessToken access = accessTokens.issue(accountUuid, accountType, sid);
        String refresh = refreshTokens.generate(sid);
        Duration refreshTtl = min(properties.refreshTokenTtl(), properties.maxLifetime());

        sessions.create(sid, new SessionOwner(accountUuid, accountType), refreshTokens.hash(refresh),
                now, access.expiresAt(), refreshTtl, properties.maxLifetime());
        return pair(access, refresh);
    }

    /**
     * 비밀번호 변경 후 요청한 브라우저의 세션(keepSid)만 남기고 그 계정의 나머지 세션을 끊는다 (AUTH-74).
     * 끊긴 세션은 기존 Access Token으로 접근하거나 Refresh Token으로 재발급할 수 없다.
     * keepSid가 없거나 이미 끝났거나 다른 계정의 세션이면 401.
     *
     * @return 끊은 세션 수
     */
    public long revokeOtherSessions(String accountUuid, String keepSid) {
        if (keepSid == null || keepSid.isBlank()) {
            throw unauthorized();
        }
        return sessions.revokeOthers(accountUuid, keepSid, clock.instant()).orElseThrow(SessionService::unauthorized);
    }

    /**
     * 그 계정의 세션을 모두 끊는다 (AUTH-88 비밀번호 재설정). 끊긴 세션은 기존 Access Token으로 접근하거나
     * Refresh Token으로 재발급할 수 없다. 계정별 세션 목록에 없는 이전 세션은 끊지 못한다.
     *
     * @return 끊은 세션 수
     */
    public long revokeAllSessions(String accountUuid) {
        return sessions.revokeAll(accountUuid, clock.instant());
    }

    /** Refresh를 회전한다. 이미 회전된 Refresh가 오면 세션을 끊고 401. */
    public TokenPair refresh(String refreshToken) {
        String sid = refreshTokens.sidOf(refreshToken).orElseThrow(SessionService::unauthorized);
        SessionOwner owner = sessions.findOwner(sid).orElseThrow(SessionService::unauthorized);

        Instant now = clock.instant();
        IssuedAccessToken access = accessTokens.issue(owner.accountUuid(), owner.accountType(), sid);
        String next = refreshTokens.generate(sid);

        var result = sessions.rotate(sid, refreshTokens.hash(refreshToken), refreshTokens.hash(next), now,
                properties.refreshTokenTtl(), properties.maxLifetime(), access.expiresAt());
        switch (result) {
            case ROTATED -> {
                return pair(access, next);
            }
            case REUSED -> {
                log.warn("Refresh Token 재사용 감지, 세션 폐기 sid={}", sid);
                throw unauthorized();
            }
            default -> throw unauthorized();
        }
    }

    /** 요청한 브라우저의 세션만 끊는다. 모르는 토큰이어도 조용히 끝낸다(멱등). */
    public void logout(String refreshToken) {
        refreshTokens.sidOf(refreshToken)
                .ifPresent(sid -> sessions.revoke(sid, refreshTokens.hash(refreshToken), clock.instant()));
    }

    private static TokenPair pair(IssuedAccessToken access, String refresh) {
        return new TokenPair(access.value(), refresh, access.expiresInSeconds());
    }

    private static Duration min(Duration a, Duration b) {
        return a.compareTo(b) <= 0 ? a : b;
    }

    private static BusinessException unauthorized() {
        return new BusinessException(ErrorCode.UNAUTHORIZED);
    }
}

package com.nirvana.auth.repository;

import com.nirvana.auth.domain.AccountType;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Repository;

/**
 * 로그인 세션 저장소 (AUTH-32·37·38·43). 각 동작은 Lua 스크립트 하나로 원자적으로 실행한다.
 *
 * <ul>
 *   <li>auth:session:{sid} 해시: accountUuid, accountType, refreshHash, loginAt, accessExpiresAt</li>
 *   <li>auth:refresh:{hash}: 현재 토큰이면 sid, 이미 회전된 토큰이면 used:sid (세션 최대 수명까지 보관)</li>
 *   <li>auth:revoked-sid:{sid}: 폐기된 세션. 남은 Access 수명 동안 Gateway가 확인한다</li>
 *   <li>auth:account-sessions:{accountUuid} 집합: 그 계정의 sid 목록. 비밀번호 변경 때 다른 세션을 찾는 데 쓴다.
 *       끝난 세션의 sid가 남아 있을 수 있어, 쓸 때 세션 해시가 있는지 함께 확인한다</li>
 * </ul>
 * 시각은 epoch 밀리초로 전달한다.
 */
@Repository
@RequiredArgsConstructor
public class SessionRedisRepository {

    private static final String USED = "used:";

    private static final RedisScript<Long> CREATE = script("""
            redis.call('HSET', KEYS[1], 'accountUuid', ARGV[2], 'accountType', ARGV[3],
                'refreshHash', ARGV[4], 'loginAt', ARGV[5], 'accessExpiresAt', ARGV[6])
            redis.call('PEXPIRE', KEYS[1], ARGV[7])
            redis.call('SET', KEYS[2], ARGV[1], 'PX', ARGV[7])
            redis.call('SADD', KEYS[3], ARGV[1])
            redis.call('PEXPIRE', KEYS[3], ARGV[8])
            return 1
            """);

    // 계정의 세션 중 ARGV[1](유지할 sid)만 남기고 폐기한다. 유지할 세션이 없거나 이 계정 것이 아니면 -1.
    // ARGV[1]이 빈 문자열이면 유지할 세션 없이 모두 폐기한다(revokeAll).
    // 세션 키는 sid 목록에서 만들므로 KEYS로 미리 넘길 수 없다(단일 Redis 전제).
    private static final RedisScript<Long> REVOKE_OTHERS = script("""
            if ARGV[1] ~= '' and redis.call('HGET', ARGV[3] .. ARGV[1], 'accountUuid') ~= ARGV[2] then
                return -1
            end
            local now = tonumber(ARGV[4])
            local revoked = 0
            for _, sid in ipairs(redis.call('SMEMBERS', KEYS[1])) do
                if sid ~= ARGV[1] then
                    local session = redis.call('HMGET', ARGV[3] .. sid, 'refreshHash', 'accessExpiresAt')
                    if session[2] then
                        local ttl = tonumber(session[2]) - now
                        if ttl > 0 then redis.call('SET', ARGV[6] .. sid, '1', 'PX', ttl) end
                    end
                    if session[1] then
                        redis.call('DEL', ARGV[5] .. session[1])
                        revoked = revoked + 1
                    end
                    redis.call('DEL', ARGV[3] .. sid)
                    redis.call('SREM', KEYS[1], sid)
                end
            end
            return revoked
            """);

    // 결과: 1 회전, 0 무효, -1 재사용 감지(세션 폐기)
    private static final RedisScript<Long> ROTATE = script("""
            local marker = redis.call('GET', KEYS[2])
            if not marker then return 0 end
            local session = redis.call('HMGET', KEYS[1], 'refreshHash', 'loginAt', 'accessExpiresAt')
            local now = tonumber(ARGV[4])
            if marker == ARGV[5] .. ARGV[1] then
                if session[3] then
                    local ttl = tonumber(session[3]) - now
                    if ttl > 0 then redis.call('SET', KEYS[4], '1', 'PX', ttl) end
                end
                redis.call('DEL', KEYS[1])
                return -1
            end
            if marker ~= ARGV[1] or session[1] ~= ARGV[2] then return 0 end
            local deadline = tonumber(session[2]) + tonumber(ARGV[7])
            if now >= deadline then return 0 end
            local ttl = math.min(tonumber(ARGV[6]), deadline - now)
            redis.call('HSET', KEYS[1], 'refreshHash', ARGV[3], 'accessExpiresAt', ARGV[8])
            redis.call('PEXPIRE', KEYS[1], ttl)
            redis.call('SET', KEYS[2], ARGV[5] .. ARGV[1], 'PX', deadline - now)
            redis.call('SET', KEYS[3], ARGV[1], 'PX', ttl)
            return 1
            """);

    // 현재 토큰이든 이미 회전된 토큰이든 그 세션을 끊는다. 모르는 토큰이면 아무것도 하지 않는다.
    private static final RedisScript<Long> REVOKE = script("""
            local marker = redis.call('GET', KEYS[2])
            if marker ~= ARGV[1] and marker ~= ARGV[3] .. ARGV[1] then return 0 end
            local accessExpiresAt = redis.call('HGET', KEYS[1], 'accessExpiresAt')
            if accessExpiresAt then
                local ttl = tonumber(accessExpiresAt) - tonumber(ARGV[2])
                if ttl > 0 then redis.call('SET', KEYS[3], '1', 'PX', ttl) end
            end
            redis.call('DEL', KEYS[1], KEYS[2])
            return 1
            """);

    private final StringRedisTemplate redis;

    /** 세션을 만들고 계정의 sid 목록에 넣는다. 목록은 마지막 로그인부터 세션 최대 수명(maxLifetime) 동안 보관한다. */
    public void create(String sid, SessionOwner owner, String refreshHash, Instant loginAt,
                       Instant accessExpiresAt, Duration refreshTtl, Duration maxLifetime) {
        run(CREATE, List.of(sessionKey(sid), refreshKey(refreshHash), accountSessionsKey(owner.accountUuid())),
                sid, owner.accountUuid(), owner.accountType().name(), refreshHash,
                millis(loginAt), millis(accessExpiresAt), Long.toString(refreshTtl.toMillis()),
                Long.toString(maxLifetime.toMillis()));
    }

    /**
     * 계정의 다른 세션을 모두 폐기한다. 각 세션의 Refresh Token을 지우고 sid를 남은 Access 수명만큼 폐기 등록한다.
     *
     * @return 폐기한 세션 수. 유지할 세션이 없거나 이 계정 것이 아니면 빈 값
     */
    public Optional<Long> revokeOthers(String accountUuid, String keepSid, Instant now) {
        if (keepSid == null || keepSid.isEmpty()) {
            return Optional.empty();
        }
        return revokeAccountSessions(accountUuid, keepSid, now);
    }

    /**
     * 계정의 세션을 모두 폐기한다. 정리 방식은 {@link #revokeOthers}와 같다.
     *
     * @return 폐기한 세션 수
     */
    public long revokeAll(String accountUuid, Instant now) {
        return revokeAccountSessions(accountUuid, "", now).orElse(0L);
    }

    private Optional<Long> revokeAccountSessions(String accountUuid, String keepSid, Instant now) {
        Long result = run(REVOKE_OTHERS, List.of(accountSessionsKey(accountUuid)),
                keepSid, accountUuid, sessionKey(""), millis(now), refreshKey(""), revokedKey(""));
        return result == null || result < 0 ? Optional.empty() : Optional.of(result);
    }

    public Optional<SessionOwner> findOwner(String sid) {
        try {
            List<Object> values = redis.opsForHash().multiGet(sessionKey(sid), List.of("accountUuid", "accountType"));
            if (values.get(0) == null || values.get(1) == null) {
                return Optional.empty();
            }
            return Optional.of(new SessionOwner((String) values.get(0), AccountType.valueOf((String) values.get(1))));
        } catch (DataAccessException exception) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, exception);
        }
    }

    public RotationResult rotate(String sid, String oldHash, String newHash, Instant now,
                                 Duration refreshTtl, Duration maxLifetime, Instant accessExpiresAt) {
        Long result = run(ROTATE,
                List.of(sessionKey(sid), refreshKey(oldHash), refreshKey(newHash), revokedKey(sid)),
                sid, oldHash, newHash, millis(now), USED,
                Long.toString(refreshTtl.toMillis()), Long.toString(maxLifetime.toMillis()), millis(accessExpiresAt));
        if (result == null) {
            return RotationResult.INVALID;
        }
        return switch (result.intValue()) {
            case 1 -> RotationResult.ROTATED;
            case -1 -> RotationResult.REUSED;
            default -> RotationResult.INVALID;
        };
    }

    public void revoke(String sid, String refreshHash, Instant now) {
        run(REVOKE, List.of(sessionKey(sid), refreshKey(refreshHash), revokedKey(sid)), sid, millis(now), USED);
    }

    private Long run(RedisScript<Long> script, List<String> keys, String... args) {
        try {
            return redis.execute(script, keys, (Object[]) args);
        } catch (DataAccessException exception) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, exception);
        }
    }

    static String sessionKey(String sid) {
        return "auth:session:" + sid;
    }

    static String refreshKey(String hash) {
        return "auth:refresh:" + hash;
    }

    static String revokedKey(String sid) {
        return "auth:revoked-sid:" + sid;
    }

    static String accountSessionsKey(String accountUuid) {
        return "auth:account-sessions:" + accountUuid;
    }

    private static String millis(Instant instant) {
        return Long.toString(instant.toEpochMilli());
    }

    private static RedisScript<Long> script(String source) {
        return RedisScript.of(source, Long.class);
    }

    public record SessionOwner(String accountUuid, AccountType accountType) {
    }

    public enum RotationResult {
        ROTATED, REUSED, INVALID
    }
}

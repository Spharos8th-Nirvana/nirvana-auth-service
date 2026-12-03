package com.nirvana.auth.repository;

import com.nirvana.auth.domain.AccountType;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Repository;

/**
 * 로그인 실패 횟수와 잠금 (AUTH-27~29, 결정 9·10).
 * 계정 유형별로 따로 세고, 없는 이메일도 똑같이 센다. 키에는 이메일 대신 해시를 쓴다.
 * 마지막 실패 후 5분 동안 실패가 없으면 횟수가 사라지고, 5회째 실패하면 5분 잠근다.
 */
@Repository
@RequiredArgsConstructor
public class LoginAttemptRedisRepository {

    static final int MAX_FAILURES = 5;
    private static final String FAILURE_WINDOW_MILLIS = "300000";
    private static final String LOCK_MILLIS = "300000";

    private static final RedisScript<Long> RECORD_FAILURE = RedisScript.of("""
            local failures = redis.call('INCR', KEYS[1])
            redis.call('PEXPIRE', KEYS[1], ARGV[1])
            if failures >= tonumber(ARGV[2]) then
                redis.call('SET', KEYS[2], '1', 'PX', ARGV[3])
                redis.call('DEL', KEYS[1])
            end
            return failures
            """, Long.class);

    private final StringRedisTemplate redis;

    public boolean isLocked(AccountType type, String email) {
        try {
            return Boolean.TRUE.equals(redis.hasKey(lockKey(type, email)));
        } catch (DataAccessException exception) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, exception);
        }
    }

    public void recordFailure(AccountType type, String email) {
        try {
            redis.execute(RECORD_FAILURE, List.of(failureKey(type, email), lockKey(type, email)),
                    FAILURE_WINDOW_MILLIS, Integer.toString(MAX_FAILURES), LOCK_MILLIS);
        } catch (DataAccessException exception) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, exception);
        }
    }

    public void clearFailures(AccountType type, String email) {
        try {
            redis.delete(failureKey(type, email));
        } catch (DataAccessException exception) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, exception);
        }
    }

    /** 실패 횟수와 잠금을 함께 지운다. 비밀번호 재설정에 성공했을 때 쓴다 (AUTH-88). */
    public void unlock(AccountType type, String email) {
        try {
            redis.delete(List.of(failureKey(type, email), lockKey(type, email)));
        } catch (DataAccessException exception) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, exception);
        }
    }

    static String failureKey(AccountType type, String email) {
        return "auth:login-fail:" + type.name() + ":" + emailHash(email);
    }

    static String lockKey(AccountType type, String email) {
        return "auth:login-lock:" + type.name() + ":" + emailHash(email);
    }

    private static String emailHash(String email) {
        try {
            byte[] normalized = email.strip().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(normalized));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}

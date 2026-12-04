package com.nirvana.auth.repository;

import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class WithdrawalRestrictionRepository {
    private static final String KEY_PREFIX = "auth:withdrawal-pending:";
    private final StringRedisTemplate redis;

    public void restrict(String uuid) {
        try {
            // Final withdrawal can be delayed beyond the grace period.
            redis.opsForValue().set(KEY_PREFIX + uuid, "1");
        } catch (DataAccessException exception) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, exception);
        }
    }

    public boolean clear(String uuid) {
        try {
            return Boolean.TRUE.equals(redis.delete(KEY_PREFIX + uuid));
        } catch (DataAccessException exception) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, exception);
        }
    }

    public void blockWithdrawnAccount(String uuid, Duration ttl) {
        try {
            redis.opsForValue().set("auth:blocked-account:" + uuid, "1", ttl);
        } catch (DataAccessException exception) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, exception);
        }
    }
}

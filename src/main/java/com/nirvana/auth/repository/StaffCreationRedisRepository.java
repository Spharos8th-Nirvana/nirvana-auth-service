package com.nirvana.auth.repository;

import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

/**
 * 직원 계정 생성 멱등 키 (AUTH-65, MEM-17). auth:staff-creation:{key}에 "운영자 UUID 공백 이메일"을 24시간 보관한다.
 * 계정을 저장하기 전에 먼저 예약하므로, 저장 직후 응답이 끊겨도 같은 키로 재시도하면 같은 계정을 알아볼 수 있다.
 */
@Repository
@RequiredArgsConstructor
public class StaffCreationRedisRepository {
    private static final String KEY_PREFIX = "auth:staff-creation:";
    private static final Duration TTL = Duration.ofHours(24);

    private final StringRedisTemplate redis;

    /**
     * 키가 비어 있으면 주어진 예약을 저장하고, 이미 있으면 먼저 저장된 예약을 돌려준다.
     */
    public Reservation reserve(String idempotencyKey, Reservation candidate) {
        String key = KEY_PREFIX + idempotencyKey;
        try {
            if (Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key, candidate.encode(), TTL))) {
                return candidate;
            }
            String stored = redis.opsForValue().get(key);
            if (stored == null) {
                // 사이에 만료됐다. 다시 예약한다.
                redis.opsForValue().set(key, candidate.encode(), TTL);
                return candidate;
            }
            return Reservation.decode(stored);
        } catch (DataAccessException exception) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, exception);
        }
    }

    public record Reservation(String operatorUuid, String email) {
        String encode() {
            return operatorUuid + " " + email;
        }

        static Reservation decode(String value) {
            int separator = value.indexOf(' ');
            return new Reservation(value.substring(0, separator), value.substring(separator + 1));
        }
    }
}

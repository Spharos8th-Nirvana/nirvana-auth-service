package com.nirvana.auth.service.token;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import org.springframework.stereotype.Component;

import com.nirvana.auth.config.InternalTokenProperties;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;

import lombok.extern.slf4j.Slf4j;

/**
 * X-Internal-Token 값이 설정한 공유 시크릿과 같은지 확인한다 (AUTH-36, 결정 34).
 * 상수 시간으로 비교하고, 없거나 다르면 401 INVALID_INTERNAL_TOKEN이다.
 */
@Slf4j
@Component
public class InternalTokenVerifier {

    static final int MIN_SECRET_LENGTH = 32;

    // 시크릿이 설정되지 않았으면 null이고 모든 요청을 거부한다
    private final byte[] expectedDigest;

    public InternalTokenVerifier(InternalTokenProperties properties) {
        String secret = properties.secret();
        if (secret == null || secret.isBlank()) {
            log.warn("INTERNAL_TOKEN_SECRET이 설정되지 않았습니다. 로그인이 필요한 API는 모두 401입니다.");
            this.expectedDigest = null;
            return;
        }
        if (secret.length() < MIN_SECRET_LENGTH) {
            throw new IllegalStateException("INTERNAL_TOKEN_SECRET은 " + MIN_SECRET_LENGTH + "자 이상이어야 합니다.");
        }
        this.expectedDigest = digest(secret);
    }

    public void verify(String presented) {
        // 길이가 달라도 비교 시간이 같도록 해시끼리 비교한다
        if (expectedDigest == null || presented == null
                || !MessageDigest.isEqual(expectedDigest, digest(presented))) {
            throw new BusinessException(ErrorCode.INVALID_INTERNAL_TOKEN);
        }
    }

    private static byte[] digest(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}

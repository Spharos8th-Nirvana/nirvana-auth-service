package com.nirvana.auth.dto.token;

import java.time.Duration;
import java.time.Instant;

/**
 * 발급한 Access Token. expiresAt은 로그아웃 시 sid 폐기 TTL 계산에 쓴다 (AUTH-38).
 */
public record IssuedAccessToken(String value, String jti, Instant issuedAt, Instant expiresAt) {

    /** 응답의 expiresIn(초). JWT iat·exp와 같은 값이다. */
    public long expiresInSeconds() {
        return Duration.between(issuedAt, expiresAt).toSeconds();
    }

    @Override
    public String toString() {
        return "IssuedAccessToken[jti=" + jti + ", expiresAt=" + expiresAt + "]";
    }
}

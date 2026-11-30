package com.nirvana.auth.dto.token;

import java.time.Instant;

/**
 * 발급한 Access Token. expiresAt은 로그아웃 시 sid 폐기 TTL 계산에 쓴다 (AUTH-38).
 */
public record IssuedAccessToken(String value, String jti, Instant expiresAt) {

    @Override
    public String toString() {
        return "IssuedAccessToken[jti=" + jti + ", expiresAt=" + expiresAt + "]";
    }
}

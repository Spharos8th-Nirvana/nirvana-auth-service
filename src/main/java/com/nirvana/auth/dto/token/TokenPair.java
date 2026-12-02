package com.nirvana.auth.dto.token;

/**
 * 로그인·재발급 결과 (AUTH-42). expiresIn은 Access Token 남은 수명(초).
 */
public record TokenPair(String accessToken, String refreshToken, long expiresIn) {

    @Override
    public String toString() {
        return "TokenPair[expiresIn=" + expiresIn + "]";
    }
}

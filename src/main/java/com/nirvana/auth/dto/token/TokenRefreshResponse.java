package com.nirvana.auth.dto.token;

/** 재발급 응답 (AUTH-42). 프론트는 refreshToken을 새 값으로 바꿔 저장한다. */
public record TokenRefreshResponse(String accessToken, String refreshToken, long expiresIn) {

    public static TokenRefreshResponse from(TokenPair tokens) {
        return new TokenRefreshResponse(tokens.accessToken(), tokens.refreshToken(), tokens.expiresIn());
    }

    @Override
    public String toString() {
        return "TokenRefreshResponse[expiresIn=" + expiresIn + "]";
    }
}

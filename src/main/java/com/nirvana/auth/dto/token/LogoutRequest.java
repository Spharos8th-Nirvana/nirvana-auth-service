package com.nirvana.auth.dto.token;

import com.fasterxml.jackson.annotation.JsonProperty;

/** refreshToken이 없어도 로그아웃은 204로 끝난다 (AUTH-38). */
public record LogoutRequest(
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String refreshToken
) {

    @Override
    public String toString() {
        return "LogoutRequest[]";
    }
}

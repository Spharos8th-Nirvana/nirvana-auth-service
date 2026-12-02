package com.nirvana.auth.dto.token;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TokenRefreshRequest(
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) @NotBlank @Size(max = 200) String refreshToken
) {

    @Override
    public String toString() {
        return "TokenRefreshRequest[]";
    }
}

package com.nirvana.auth.dto.login;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 비밀번호 정책은 가입 때 검사하므로 로그인에서는 필수 여부만 본다. */
public record LoginRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) @NotBlank @Size(max = 128) String password
) {

    @Override
    public String toString() {
        return "LoginRequest[email=" + email + "]";
    }
}
